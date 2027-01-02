package io.nuvia.design.core

/** Priority is advisory: platform adapters must not let speculative work starve visible content. */
enum class ImageLoadPriority { PREFETCH, VISIBLE, FOCUSED }

enum class ImageScaleMode { FIT, CROP, FILL_BOUNDS }

enum class ImageNetworkPolicy { ALLOW, LOCAL_ONLY }

enum class ImageCachePolicy { DEFAULT, MEMORY_ONLY, BYPASS }

/** Stable identity for a decoded image variant; priority and network policy do not affect identity. */
data class ImageCacheKey(
    val uri: String,
    val targetWidthPx: Int,
    val targetHeightPx: Int,
    val scaleMode: ImageScaleMode = ImageScaleMode.CROP,
) {
    init {
        require(uri.isNotBlank())
        require(targetWidthPx > 0)
        require(targetHeightPx > 0)
    }
}

/** Platform-neutral request. Decoding, networking and bitmap ownership stay in the adapter. */
data class ImageLoadRequest(
    val key: ImageCacheKey,
    val priority: ImageLoadPriority = ImageLoadPriority.VISIBLE,
    val networkPolicy: ImageNetworkPolicy = ImageNetworkPolicy.ALLOW,
    val cachePolicy: ImageCachePolicy = ImageCachePolicy.DEFAULT,
)

/** Result of decoding one image. decodedBytes is the adapter's measured decoded allocation. */
sealed interface ImageLoadResult<out T> {
    data class Ready<T>(
        val value: T,
        val widthPx: Int,
        val heightPx: Int,
        val decodedBytes: Long,
    ) : ImageLoadResult<T> {
        init {
            require(widthPx > 0)
            require(heightPx > 0)
            require(decodedBytes >= 0L)
        }
    }

    data object Empty : ImageLoadResult<Nothing>
    data object Offline : ImageLoadResult<Nothing>
    data object Cancelled : ImageLoadResult<Nothing>
    data class Failed(val reasonCode: String) : ImageLoadResult<Nothing> {
        init { require(reasonCode.isNotBlank()) }
    }
}

/** Adapter contract. Implementations must check cancellation around blocking and decode work. */
fun interface ImageLoader<T : Any> {
    fun load(request: ImageLoadRequest, cancellation: PrefetchCancellation): ImageLoadResult<T>
}

/** Cache accounting contract; actual storage remains in the platform adapter/coordinator. */
data class ImageMemoryBudget(
    val maxDecodedBytes: Long = 24L * 1024L * 1024L,
    val maxEntries: Int = 8,
    val maxConcurrentDecodes: Int = 2,
) {
    init {
        require(maxDecodedBytes >= 0L)
        require(maxEntries >= 0)
        require(maxConcurrentDecodes in 1..8)
    }

    fun canCache(decodedBytes: Long): Boolean =
        decodedBytes >= 0L && maxEntries > 0 && decodedBytes <= maxDecodedBytes && maxDecodedBytes > 0L
}
