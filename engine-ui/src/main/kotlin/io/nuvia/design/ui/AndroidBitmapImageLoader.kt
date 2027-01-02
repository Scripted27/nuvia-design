package io.nuvia.design.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import io.nuvia.design.core.ImageCacheKey
import io.nuvia.design.core.ImageCachePolicy
import io.nuvia.design.core.ImageLoadRequest
import io.nuvia.design.core.ImageLoadResult
import io.nuvia.design.core.ImageLoader
import io.nuvia.design.core.ImageMemoryBudget
import io.nuvia.design.core.ImageNetworkPolicy
import io.nuvia.design.core.ImageScaleMode
import io.nuvia.design.core.PrefetchCancellation
import io.nuvia.design.core.PrefetchCancelledException
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Android bitmap adapter for the platform-neutral image contract.
 *
 * Call load() from a worker managed by PrefetchCoordinator, never from the main thread.
 * It supports content/resource/file and HTTP(S) URIs, cooperative cancellation, bounded
 * decode concurrency, a byte- and entry-bounded in-memory LRU, and target-sized variants.
 * No disk cache or app-specific data source is introduced.
 */
class AndroidBitmapImageLoader private constructor(
    context: Context,
    private val budget: ImageMemoryBudget,
    private val connectTimeoutMs: Int,
    private val readTimeoutMs: Int,
    private val afterCachePublication: (() -> Unit)?,
) : ImageLoader<Bitmap>, Closeable {
    constructor(
        context: Context,
        budget: ImageMemoryBudget = ImageMemoryBudget(),
        connectTimeoutMs: Int = 5_000,
        readTimeoutMs: Int = 10_000,
    ) : this(context, budget, connectTimeoutMs, readTimeoutMs, null)

    // Internal instrumentation seam: observe the exact ownership transfer
    // without modifying the public loader API or holding the cache lock.
    internal constructor(
        context: Context,
        budget: ImageMemoryBudget,
        afterCachePublication: () -> Unit,
    ) : this(context, budget, 5_000, 10_000, afterCachePublication)

    private val appContext = context.applicationContext
    private val decodePermits = Semaphore(budget.maxConcurrentDecodes)
    private val memoryCache = object : LruCache<ImageCacheKey, Bitmap>(
        budget.maxDecodedBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1),
    ) {
        override fun sizeOf(key: ImageCacheKey, value: Bitmap): Int = value.allocationByteCount
    }

    init {
        require(connectTimeoutMs > 0)
        require(readTimeoutMs > 0)
    }

    override fun load(
        request: ImageLoadRequest,
        cancellation: PrefetchCancellation,
    ): ImageLoadResult<Bitmap> {
        if (cancellation.isCancelled) return ImageLoadResult.Cancelled
        if (request.cachePolicy != ImageCachePolicy.BYPASS) {
            memoryCache.get(request.key)?.let { cached ->
                if (!cached.isRecycled) return ready(cached)
                // A recycled entry must never be served again.
                synchronized(memoryCache) {
                    if (memoryCache.get(request.key) === cached) memoryCache.remove(request.key)
                }
            }
        }
        val uri = Uri.parse(request.key.uri)
        val scheme = uri.scheme?.lowercase()
        if (request.networkPolicy == ImageNetworkPolicy.LOCAL_ONLY && scheme in setOf("http", "https")) {
            return ImageLoadResult.Failed("network_disallowed")
        }

        try {
            while (!decodePermits.tryAcquire(100, TimeUnit.MILLISECONDS)) {
                if (cancellation.isCancelled) return ImageLoadResult.Cancelled
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            return if (cancellation.isCancelled) ImageLoadResult.Cancelled
            else ImageLoadResult.Failed("interrupted")
        }

        try {
            cancellation.throwIfCancelled()
            val encoded = readEncoded(uri, cancellation)
            cancellation.throwIfCancelled()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(encoded, 0, encoded.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return ImageLoadResult.Empty

            // Bound the decoded allocation before allocating it: the byte
            // budget when one is declared, otherwise 4x the target pixels.
            // Encoded size alone does not bound decoded size (a compressible
            // panoramic image can expand arbitrarily).
            val maxDecodedPixels = if (budget.maxDecodedBytes > 0L) {
                maxOf(1L, budget.maxDecodedBytes / 4L)
            } else {
                request.key.targetWidthPx.toLong() * request.key.targetHeightPx.toLong() * 4L
            }
            val sampleSize = calculateImageSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                request.key.targetWidthPx,
                request.key.targetHeightPx,
                maxDecodedPixels,
            )
            val decoded = BitmapFactory.decodeByteArray(
                encoded,
                0,
                encoded.size,
                BitmapFactory.Options().apply { inSampleSize = sampleSize; inPreferredConfig = Bitmap.Config.ARGB_8888 },
            ) ?: return ImageLoadResult.Empty
            if (cancellation.isCancelled) {
                decoded.recycle()
                return ImageLoadResult.Cancelled
            }
            val output = try {
                scaleImageVariant(
                    decoded,
                    request.key.targetWidthPx,
                    request.key.targetHeightPx,
                    request.key.scaleMode,
                )
            } catch (failure: Exception) {
                if (!decoded.isRecycled) decoded.recycle()
                throw failure
            }
            if (output !== decoded && !decoded.isRecycled) decoded.recycle()
            // Publication transfers ownership. Another load may obtain the bitmap
            // immediately, even if this request is cancelled before returning.
            var published = false
            if (request.cachePolicy != ImageCachePolicy.BYPASS &&
                budget.canCache(output.allocationByteCount.toLong())
            ) {
                synchronized(memoryCache) {
                    if (!cancellation.isCancelled) {
                        memoryCache.put(request.key, output)
                        published = true
                        val snapshot = memoryCache.snapshot()
                        val extra = snapshot.size - budget.maxEntries
                        if (extra > 0) snapshot.keys.take(extra).forEach { memoryCache.remove(it) }
                    }
                }
            }
            if (published) afterCachePublication?.invoke()
            if (cancellation.isCancelled) {
                if (published) {
                    synchronized(memoryCache) {
                        if (memoryCache.get(request.key) === output) memoryCache.remove(request.key)
                    }
                } else if (!output.isRecycled) {
                    output.recycle()
                }
                return ImageLoadResult.Cancelled
            }
            return ready(output)
        } catch (_: PrefetchCancelledException) {
            return ImageLoadResult.Cancelled
        } catch (_: UnknownHostException) {
            return if (cancellation.isCancelled) ImageLoadResult.Cancelled
            else ImageLoadResult.Offline
        } catch (failure: Exception) {
            // Cancellation interrupts blocking IO by disconnecting/closing;
            // the resulting IOException is a cancellation, not a failure.
            return if (cancellation.isCancelled) ImageLoadResult.Cancelled
            else ImageLoadResult.Failed(failure.javaClass.simpleName.ifBlank { "image_load_failed" })
        } finally {
            decodePermits.release()
        }
    }

    /** Drops every cached bitmap reference. In-use bitmaps are not recycled. */
    override fun close() {
        synchronized(memoryCache) { memoryCache.evictAll() }
    }

    private fun ready(bitmap: Bitmap) = ImageLoadResult.Ready(
        value = bitmap,
        widthPx = bitmap.width,
        heightPx = bitmap.height,
        decodedBytes = bitmap.allocationByteCount.toLong(),
    )

    private fun readEncoded(uri: Uri, cancellation: PrefetchCancellation): ByteArray {
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            val connection = URL(uri.toString()).openConnection() as HttpURLConnection
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.instanceFollowRedirects = true
            // Interrupt a blocked connect/read on cancellation instead of
            // waiting for the socket timeout.
            cancellation.onCancel { connection.disconnect() }
            try {
                cancellation.throwIfCancelled()
                connection.connect()
                val status = connection.responseCode
                if (status !in 200..299) throw IOException("http_$status")
                return connection.inputStream.use { readBounded(it, cancellation) }
            } finally {
                connection.disconnect()
            }
        }
        val stream: InputStream = when (scheme) {
            "content", "android.resource" -> appContext.contentResolver.openInputStream(uri)
                ?: return ByteArray(0)
            "file" -> FileInputStream(File(uri.path ?: throw IOException("invalid_file_uri")))
            null -> FileInputStream(File(uri.toString()))
            else -> throw IOException("unsupported_uri_scheme")
        }
        cancellation.onCancel { runCatching { stream.close() } }
        return stream.use { readBounded(it, cancellation) }
    }

    private fun readBounded(input: InputStream, cancellation: PrefetchCancellation): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            cancellation.throwIfCancelled()
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_ENCODED_BYTES) throw IOException("encoded_image_too_large")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private companion object {
        const val MAX_ENCODED_BYTES = 32 * 1024 * 1024
    }
}
