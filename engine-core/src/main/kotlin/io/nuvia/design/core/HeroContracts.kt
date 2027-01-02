package io.nuvia.design.core

/** Platform-neutral Hero content contracts. Artwork loading/rendering stays client-owned. */

data class HeroArtwork(
    val id: String,
    val uri: String,
    val contentDescription: String? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
) {
    init {
        require(id.isNotBlank())
        require(uri.isNotBlank())
        require(widthPx == null || widthPx > 0)
        require(heightPx == null || heightPx > 0)
    }
}

data class HeroMetadata(
    val subtitle: String? = null,
    val description: String? = null,
    val badges: List<String> = emptyList(),
)

data class HeroAction(
    val id: String,
    val label: String,
    val enabled: Boolean = true,
) {
    init {
        require(id.isNotBlank())
        require(label.isNotBlank())
    }
}

data class HeroItem(
    val id: String,
    val artwork: HeroArtwork,
    val title: String,
    val metadata: HeroMetadata = HeroMetadata(),
    val actions: List<HeroAction> = emptyList(),
) {
    init {
        require(id.isNotBlank())
        require(title.isNotBlank())
    }
}

sealed interface HeroContentState {
    data object Loading : HeroContentState
    data class Ready(val items: List<HeroItem>, val selectedIndex: Int = 0) : HeroContentState {
        init {
            require(items.size <= HeroContentPolicy.MAX_ITEMS)
            require(items.isNotEmpty())
            require(selectedIndex in items.indices)
            require(items.map { it.id }.distinct().size == items.size)
        }
    }
    /** Snapshot published while an aggregate source cascade still has sources to inspect. */
    data class PartiallyReady(
        val items: List<HeroItem>,
        val selectedIndex: Int = 0,
        val remainingSourceCount: Int,
    ) : HeroContentState {
        init {
            require(items.size in 1..HeroContentPolicy.MAX_ITEMS)
            require(selectedIndex in items.indices)
            require(items.map { it.id }.distinct().size == items.size)
            require(remainingSourceCount > 0)
        }
    }
    data object Empty : HeroContentState
    data object Offline : HeroContentState
    data class Failed(val sourceId: String, val reason: String) : HeroContentState
    data object Cancelled : HeroContentState
}

/** Rendering values are separate from focus/navigation state by design. */
data class HeroVisualState(
    val artworkAlpha: Float = 1f,
    val crossfadeProgress: Float = 0f,
    val parallaxOffset: Float = 0f,
    val readabilityGradientEnabled: Boolean = true,
) {
    init {
        require(artworkAlpha.isFinite() && artworkAlpha in 0f..1f)
        require(crossfadeProgress.isFinite() && crossfadeProgress in 0f..1f)
        require(parallaxOffset.isFinite())
    }
}

data class HeroMotionTokens(
    val rotationIntervalMs: Long = 8_000L,
    val crossfadeDurationMs: Long = 700L,
    val reduceMotion: Boolean = false,
    val expensiveEffectsEnabled: Boolean = true,
) {
    init {
        require(rotationIntervalMs > 0L)
        require(crossfadeDurationMs > 0L)
    }

    fun forConstrainedHardware(): HeroMotionTokens = copy(
        crossfadeDurationMs = maxOf(crossfadeDurationMs, 900L),
        expensiveEffectsEnabled = false,
    )
}

data class HeroRotationSnapshot(
    val currentIndex: Int,
    val nextIndex: Int,
    val crossfadeProgress: Float,
    val isCrossfading: Boolean,
)

/**
 * Deterministic artwork rotation. It deliberately has no focus field or focus callback:
 * callers retain focus ownership while only the artwork index changes.
 */
class HeroRotationMachine(private val tokens: HeroMotionTokens = HeroMotionTokens()) {
    private var phaseElapsedMs = 0L
    private var currentIndex = 0

    fun reset(index: Int = 0) {
        require(index >= 0)
        currentIndex = index
        phaseElapsedMs = 0L
    }

    fun advance(deltaMs: Long, itemCount: Int, paused: Boolean = false): HeroRotationSnapshot {
        require(deltaMs >= 0L)
        require(itemCount >= 0)
        if (itemCount == 0) return HeroRotationSnapshot(0, 0, 0f, false)
        currentIndex %= itemCount
        if (!paused && !tokens.reduceMotion && itemCount > 1 && deltaMs > 0L) {
            val cycle = tokens.rotationIntervalMs + tokens.crossfadeDurationMs
            val total = phaseElapsedMs + deltaMs
            val rotations = total / cycle
            phaseElapsedMs = total % cycle
            if (rotations > 0L) currentIndex = (currentIndex + (rotations % itemCount).toInt()) % itemCount
        }
        val fading = !tokens.reduceMotion && itemCount > 1 &&
            phaseElapsedMs >= tokens.rotationIntervalMs
        val progress = if (fading) {
            ((phaseElapsedMs - tokens.rotationIntervalMs).toFloat() /
                tokens.crossfadeDurationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
        return HeroRotationSnapshot(
            currentIndex = currentIndex,
            nextIndex = (currentIndex + 1) % itemCount,
            crossfadeProgress = progress,
            isCrossfading = fading,
        )
    }
}

object HeroScrollPolicy {
    const val RESTING_ALPHA = 1f
    const val MINIMUM_ALPHA = 0.35f

    /** Progress is clamped; invalid geometry safely returns the fully visible resting state. */
    fun alpha(scrollProgress: Float, fadeDistancePx: Float): Float {
        if (!scrollProgress.isFinite() || !fadeDistancePx.isFinite() || fadeDistancePx <= 0f) {
            return RESTING_ALPHA
        }
        val progress = scrollProgress.coerceAtLeast(0f)
        return (RESTING_ALPHA - progress / fadeDistancePx).coerceIn(MINIMUM_ALPHA, RESTING_ALPHA)
    }
}

object HeroParallaxPolicy {
    const val MAX_FACTOR = 0.4f

    fun offset(scrollPx: Float, factor: Float = MAX_FACTOR, maxOffsetPx: Float): Float {
        if (!scrollPx.isFinite() || !factor.isFinite() || !maxOffsetPx.isFinite() || maxOffsetPx <= 0f) {
            return 0f
        }
        val boundedFactor = factor.coerceIn(-MAX_FACTOR, MAX_FACTOR)
        return (scrollPx * boundedFactor).coerceIn(-maxOffsetPx, maxOffsetPx)
    }
}

enum class HeroSourceCloseReason {
    ACCEPTED,
    EMPTY,
    CHILD_PROFILE_BLOCKED,
    EXTERNAL_OPT_IN_REQUIRED,
    OFFLINE_NETWORK_BLOCKED,
    ITEM_LIMIT_REACHED,
    STRATEGY_SATISFIED,
    CANCELLED,
    SOURCE_FAILED,
}

data class HeroSourceMetrics(
    val sourceId: String,
    val invoked: Boolean,
    val returnedCount: Int,
    val acceptedCount: Int,
    val closeReason: HeroSourceCloseReason,
    val failureType: String? = null,
)

data class HeroPipelineMetrics(val sources: List<HeroSourceMetrics>) {
    val invokedSources: Int get() = sources.count { it.invoked }
    val skippedSources: Int get() = sources.count { !it.invoked }
    val acceptedItems: Int get() = sources.sumOf { it.acceptedCount }
    val closedByReason: Map<HeroSourceCloseReason, Int>
        get() = sources.groupingBy { it.closeReason }.eachCount()
}

data class HeroContentPolicy(
    val childProfile: Boolean = false,
    val externalSourcesOptIn: Boolean = false,
    val online: Boolean = true,
) {
    companion object { const val MAX_ITEMS = 8 }
}

/**
 * Controls how ordered Hero sources contribute content.
 * AGGREGATE preserves all unique items; FIRST_ACCEPTED stops after the first
 * source that contributes at least one globally unique item.
 */
enum class HeroSourceStrategy {
    AGGREGATE,
    FIRST_ACCEPTED,
}

/**
 * Editorial selection, displayed artwork and focused action are intentionally
 * independent so artwork rotation never steals focus or changes the selection.
 */
data class HeroInteractionState(
    val selectedItemId: String? = null,
    val displayedArtworkId: String? = null,
    val focusedActionId: String? = null,
) {
    init {
        require(selectedItemId == null || selectedItemId.isNotBlank())
        require(displayedArtworkId == null || displayedArtworkId.isNotBlank())
        require(focusedActionId == null || focusedActionId.isNotBlank())
    }
}

data class HeroSourceRequest(
    val maxItems: Int,
    val policy: HeroContentPolicy,
)

class HeroSourceCancellation {
    @Volatile var isCancelled: Boolean = false
        private set
    fun cancel() { isCancelled = true }
    fun throwIfCancelled() { check(!isCancelled) { "Hero source request cancelled" } }
}

interface HeroSource {
    val id: String
    val external: Boolean
    val requiresNetwork: Boolean
    fun load(request: HeroSourceRequest, cancellation: HeroSourceCancellation): List<HeroItem>
}

/** Ordered, client-configured source cascade. Policy checks happen before load() is invoked. */
class HeroSourcePipeline(
    private val sources: List<HeroSource>,
    private val strategy: HeroSourceStrategy = HeroSourceStrategy.AGGREGATE,
) {
    init {
        require(sources.all { it.id.isNotBlank() })
        require(sources.map { it.id }.distinct().size == sources.size)
    }

    fun load(
        policy: HeroContentPolicy,
        cancellation: HeroSourceCancellation = HeroSourceCancellation(),
        maxItems: Int = HeroContentPolicy.MAX_ITEMS,
        onProgress: (HeroContentState.PartiallyReady) -> Unit = {},
    ): HeroPipelineResult {
        require(maxItems in 1..HeroContentPolicy.MAX_ITEMS)
        val accepted = mutableListOf<HeroItem>()
        val metrics = mutableListOf<HeroSourceMetrics>()

        for ((sourceIndex, source) in sources.withIndex()) {
            if (strategy == HeroSourceStrategy.FIRST_ACCEPTED && accepted.isNotEmpty()) {
                metrics += HeroSourceMetrics(source.id, false, 0, 0, HeroSourceCloseReason.STRATEGY_SATISFIED)
                continue
            }
            if (accepted.size >= maxItems) {
                metrics += HeroSourceMetrics(source.id, false, 0, 0, HeroSourceCloseReason.ITEM_LIMIT_REACHED)
                continue
            }
            if (cancellation.isCancelled) {
                metrics += HeroSourceMetrics(source.id, false, 0, 0, HeroSourceCloseReason.CANCELLED)
                continue
            }
            val blocked = when {
                source.external && policy.childProfile -> HeroSourceCloseReason.CHILD_PROFILE_BLOCKED
                source.external && !policy.externalSourcesOptIn -> HeroSourceCloseReason.EXTERNAL_OPT_IN_REQUIRED
                source.requiresNetwork && !policy.online -> HeroSourceCloseReason.OFFLINE_NETWORK_BLOCKED
                else -> null
            }
            if (blocked != null) {
                metrics += HeroSourceMetrics(source.id, false, 0, 0, blocked)
                continue
            }

            try {
                cancellation.throwIfCancelled()
                val remaining = maxItems - accepted.size
                val loaded = source.load(HeroSourceRequest(remaining, policy), cancellation)
                val acceptedIds = accepted.mapTo(mutableSetOf()) { it.id }
                val unique = loaded.distinctBy { it.id }
                    .filter { acceptedIds.add(it.id) }
                    .take(remaining)
                accepted += unique
                if (
                    unique.isNotEmpty() &&
                    strategy == HeroSourceStrategy.AGGREGATE &&
                    sourceIndex < sources.lastIndex
                ) {
                    onProgress(
                        HeroContentState.PartiallyReady(
                            items = accepted.toList(),
                            selectedIndex = 0,
                            remainingSourceCount = sources.size - sourceIndex - 1,
                        )
                    )
                }
                metrics += HeroSourceMetrics(
                    sourceId = source.id,
                    invoked = true,
                    returnedCount = loaded.size,
                    acceptedCount = unique.size,
                    closeReason = if (unique.isEmpty()) HeroSourceCloseReason.EMPTY else HeroSourceCloseReason.ACCEPTED,
                )
            } catch (_: IllegalStateException) {
                if (cancellation.isCancelled) {
                    metrics += HeroSourceMetrics(source.id, false, 0, 0, HeroSourceCloseReason.CANCELLED)
                    break
                }
                metrics += HeroSourceMetrics(source.id, true, 0, 0, HeroSourceCloseReason.SOURCE_FAILED, "IllegalStateException")
            } catch (failure: Exception) {
                metrics += HeroSourceMetrics(source.id, true, 0, 0, HeroSourceCloseReason.SOURCE_FAILED, failure.javaClass.simpleName)
            }
        }
        return HeroPipelineResult(
            state = when {
                cancellation.isCancelled -> HeroContentState.Cancelled
                accepted.isNotEmpty() -> HeroContentState.Ready(accepted, 0)
                !policy.online && sources.none { it.external && !policy.childProfile } -> HeroContentState.Offline
                else -> HeroContentState.Empty
            },
            metrics = HeroPipelineMetrics(metrics),
        )
    }
}

data class HeroPipelineResult(val state: HeroContentState, val metrics: HeroPipelineMetrics)

data class HeroMemoryBudget(
    val maxCacheBytes: Long = 24L * 1024L * 1024L,
    val maxCacheEntries: Int = 8,
    val maxPrefetchItems: Int = 2,
) {
    init {
        require(maxCacheBytes >= 0L)
        require(maxCacheEntries >= 0)
        require(maxPrefetchItems in 0..2)
    }

    /** Only the currently visible artwork and its immediate successor may be prefetched. */
    fun prefetchIndices(currentIndex: Int, itemCount: Int): List<Int> {
        require(itemCount >= 0)
        if (itemCount == 0 || maxPrefetchItems == 0) return emptyList()
        require(currentIndex in 0 until itemCount)
        return buildList {
            add(currentIndex)
            if (maxPrefetchItems > 1 && itemCount > 1) add((currentIndex + 1) % itemCount)
        }
    }
}
