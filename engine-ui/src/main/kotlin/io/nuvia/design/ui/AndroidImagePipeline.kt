package io.nuvia.design.ui

import android.content.Context
import android.graphics.Bitmap
import io.nuvia.design.core.ImageCacheKey
import io.nuvia.design.core.ImageCachePolicy
import io.nuvia.design.core.ImageLoadRequest
import io.nuvia.design.core.ImageLoadResult
import io.nuvia.design.core.ImageMemoryBudget
import io.nuvia.design.core.ImageNetworkPolicy
import io.nuvia.design.core.PrefetchBudget
import io.nuvia.design.core.PrefetchCancellation
import io.nuvia.design.core.PrefetchCoordinator
import io.nuvia.design.core.PrefetchHandle
import io.nuvia.design.core.PrefetchLoadResult
import io.nuvia.design.core.PrefetchCounters
import io.nuvia.design.core.PrefetchLoader
import io.nuvia.design.core.PrefetchScope
import io.nuvia.design.core.PrefetchState
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap

/**
 * Bounded Android image pipeline backed by the engine's single PrefetchCoordinator.
 *
 * Decoded variants are keyed by ImageCacheKey, so request priority and network policy
 * do not create different cache identities. For simultaneous requests of the same key,
 * the first request supplies network policy until that shared load completes.
 *
 * Coordinator-owned LRU accounting is authoritative. The underlying bitmap adapter's
 * private cache is disabled here to avoid double-retaining/counting the same bitmap.
 * BYPASS requests are deliberately separate and must be run on a worker by the caller.
 */
class AndroidImagePipeline(
    context: Context,
    private val imageBudget: ImageMemoryBudget = ImageMemoryBudget(),
    connectTimeoutMs: Int = 5_000,
    readTimeoutMs: Int = 10_000,
) : Closeable {
    private val optionsByKey = ConcurrentHashMap<ImageCacheKey, ImageLoadRequest>()
    private val bitmapLoader = AndroidBitmapImageLoader(
        context = context,
        budget = ImageMemoryBudget(
            // Real byte budget: it bounds the decoded allocation even though
            // the adapter cache itself stays disabled (maxEntries = 0).
            maxDecodedBytes = imageBudget.maxDecodedBytes,
            maxEntries = 0,
            maxConcurrentDecodes = imageBudget.maxConcurrentDecodes,
        ),
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs,
    )
    private val coordinator = PrefetchCoordinator(
        budget = PrefetchBudget(
            maxConcurrentRequests = imageBudget.maxConcurrentDecodes,
            maxEntries = imageBudget.maxEntries,
            maxBytes = imageBudget.maxDecodedBytes,
        ),
        // A bitmap produced for a request cancelled before delivery was
        // never handed out: recycle it instead of leaking the allocation.
        onDiscardedValue = { bitmap -> if (!bitmap.isRecycled) bitmap.recycle() },
        loader = PrefetchLoader<ImageCacheKey, Bitmap> { key, cancellation ->
            val request = optionsByKey[key] ?: ImageLoadRequest(key)
            bitmapLoader.load(request.copy(cachePolicy = ImageCachePolicy.BYPASS), cancellation)
                .toPrefetchLoadResult()
        },
    )

    /** Request a shared, cancellable, byte-bounded decoded image variant. */
    fun request(
        key: ImageCacheKey,
        networkPolicy: ImageNetworkPolicy = ImageNetworkPolicy.ALLOW,
    ): PrefetchHandle<Bitmap> {
        check(!closed) { "AndroidImagePipeline is closed" }
        val request = ImageLoadRequest(
            key = key,
            networkPolicy = networkPolicy,
            cachePolicy = ImageCachePolicy.DEFAULT,
        )
        optionsByKey.putIfAbsent(key, request)
        val handle = coordinator.request(key)
        // Remove only our own options: a fresh request for the same key after
        // cancellation must not lose its network policy to this completion.
        handle.completion.whenComplete { _, _ -> optionsByKey.remove(key, request) }
        return handle
    }

    /** Screen-scoped request: [scope] cancellation cancels this load. */
    fun request(
        key: ImageCacheKey,
        scope: PrefetchScope,
        networkPolicy: ImageNetworkPolicy = ImageNetworkPolicy.ALLOW,
    ): PrefetchHandle<Bitmap> = scope.track(request(key, networkPolicy))

    /** New cancellation scope for one screen/grid/row. Close it on exit. */
    fun newScope(): PrefetchScope = PrefetchScope()

    /** Direct uncached load for explicit BYPASS use; call from a worker, never the main thread. */
    fun loadUncached(
        request: ImageLoadRequest,
        cancellation: PrefetchCancellation,
    ): ImageLoadResult<Bitmap> {
        require(request.cachePolicy == ImageCachePolicy.BYPASS) {
            "loadUncached requires ImageCachePolicy.BYPASS."
        }
        check(!closed) { "AndroidImagePipeline is closed" }
        return bitmapLoader.load(request, cancellation)
    }

    fun cancel(key: ImageCacheKey): Boolean = coordinator.cancel(key)

    fun cancelAll() = coordinator.cancelAll()

    /** Cancels in-flight loads whose key matches (for example one screen's URI prefix). */
    fun cancelMatching(predicate: (ImageCacheKey) -> Boolean): Int =
        coordinator.cancelMatching(predicate)

    /** Started/cache-hit/ready/empty/offline/failed/cancelled counters. */
    fun counters(): PrefetchCounters = coordinator.counters()

    fun cachedEntryCount(): Int = coordinator.cachedEntryCount()

    fun cachedBytes(): Long = coordinator.cachedBytes()

    fun inFlightCount(): Int = coordinator.inFlightCount()

    /** A lightweight state snapshot for diagnostics without exposing cache internals. */
    fun stateOf(handle: PrefetchHandle<Bitmap>): PrefetchState<Bitmap> = handle.state

    @Volatile private var closed = false

    override fun close() {
        closed = true
        coordinator.close()
        bitmapLoader.close()
        optionsByKey.clear()
    }
}

internal fun <T : Any> ImageLoadResult<T>.toPrefetchLoadResult(): PrefetchLoadResult<T> =
    when (this) {
        is ImageLoadResult.Ready -> PrefetchLoadResult.Ready(value, decodedBytes)
        ImageLoadResult.Empty -> PrefetchLoadResult.Empty
        ImageLoadResult.Offline -> PrefetchLoadResult.Offline
        ImageLoadResult.Cancelled -> throw io.nuvia.design.core.PrefetchCancelledException()
        is ImageLoadResult.Failed -> PrefetchLoadResult.Failure(IllegalStateException(reasonCode))
    }
