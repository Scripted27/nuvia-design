package io.nuvia.design.core

/**
 * Generic multimedia presentation contracts (NUV-PIS-004).
 *
 * The engine owns the frame, focus, tokens and state presentation only.
 * The host owns the actual surface/player/source (for example a TV input
 * view, a player view or a plain Compose slot) and drives [EngineMediaState].
 * Nothing here knows about channels, applications, updates or any launcher
 * business logic, and nothing here touches protected-surface rules: a host
 * surface that the platform protects stays protected, the frame only clips
 * and decorates around it.
 */

/** Host-driven presentation state of a generic media frame. */
enum class EngineMediaState {
    /** No content attached yet; the frame shows its empty presentation. */
    IDLE,

    /** Host is preparing content; indeterminate progress is shown. */
    LOADING,

    /** Content is visible and playing/presented normally. */
    PRESENTING,

    /** Content is visible but paused by the host. */
    PAUSED,

    /** Content is visible but temporarily starved; progress is shown. */
    BUFFERING,

    /** Host reported a recoverable failure; a message may be shown. */
    ERROR,

    /** Content cannot be presented on this host right now. */
    UNAVAILABLE,
}

/** Kind of host surface placed inside the frame, for documentation/audit. */
enum class EngineMediaSurfaceKind {
    /** Pure Compose content supplied by the host slot. */
    COMPOSE,

    /** A classic Android [android.view.View] hosted through AndroidView. */
    ANDROID_VIEW,

    /** Host-owned SurfaceView (separate surface, own compositing rules). */
    SURFACE_VIEW,

    /** Host-owned TextureView (composited like a normal view). */
    TEXTURE_VIEW,
}

/**
 * Presentation tokens for [io.nuvia.design.ui] media frames.
 * Defaults are starting values to validate by measurement on real hardware.
 */
data class EngineMediaTokens(
    val cornerRadiusDp: Float = 16f,
    val borderWidthDp: Float = 3f,
    val focusedScale: Float = 1.02f,
    val animationDurationMs: Int = 150,
    val reduceMotion: Boolean = false,
) {
    init {
        require(cornerRadiusDp.isFinite() && cornerRadiusDp >= 0f)
        require(borderWidthDp.isFinite() && borderWidthDp >= 0f)
        require(focusedScale.isFinite() && focusedScale >= 1f)
        require(animationDurationMs >= 0)
    }

    /** Effective animation duration: reduced motion means no animation. */
    val effectiveAnimationDurationMs: Int
        get() = if (reduceMotion) 0 else animationDurationMs

    fun scaleFor(focused: Boolean, enabled: Boolean): Float =
        if (focused && enabled && !reduceMotion) focusedScale else 1f
}

/** Validated width/height ratio for a media frame, e.g. 16:9. */
data class EngineAspectRatio(val width: Float, val height: Float) {
    init {
        require(width.isFinite() && width > 0f) { "Aspect width must be positive." }
        require(height.isFinite() && height > 0f) { "Aspect height must be positive." }
    }

    val ratio: Float get() = width / height

    companion object {
        val WIDESCREEN_16_9 = EngineAspectRatio(16f, 9f)
        val STANDARD_4_3 = EngineAspectRatio(4f, 3f)
        val CINEMA_21_9 = EngineAspectRatio(21f, 9f)
    }
}

/**
 * Hero colour tokens (ARGB), replacing hard-coded colours progressively.
 * Defaults preserve the previous dark-hero presentation exactly.
 */
data class HeroColorTokens(
    val containerArgb: Long = 0xFF101722,
    val accentArgb: Long = 0xFF9BE5D4,
    val onAccentArgb: Long = 0xFF10221F,
    val contentArgb: Long = 0xFFFFFFFF,
    val scrimArgb: Long = 0xFF000000,
)

/**
 * Adaptive hero height for a viewport height in dp.
 *
 * Replaces the fixed 520 dp gallery height: the hero takes a share of the
 * available height so 720p, 1080p and 4K logical layouts all keep room for
 * the content below, while never exceeding the historical 520 dp ceiling
 * on tall viewports. Values are presentation defaults to confirm by
 * measured device validation, not quality limits.
 */
fun adaptiveHeroHeightDp(viewportHeightDp: Float): Float {
    require(viewportHeightDp.isFinite() && viewportHeightDp > 0f)
    return (viewportHeightDp * 0.62f).coerceIn(220f, 520f)
}

/** Logical layout classes the engine adapts to, by viewport width in dp. */
enum class EngineViewportClass { COMPACT, MEDIUM, EXPANDED }

fun viewportClassForWidthDp(widthDp: Float): EngineViewportClass {
    require(widthDp.isFinite() && widthDp > 0f)
    return when {
        widthDp < 960f -> EngineViewportClass.COMPACT
        widthDp < 1600f -> EngineViewportClass.MEDIUM
        else -> EngineViewportClass.EXPANDED
    }
}
