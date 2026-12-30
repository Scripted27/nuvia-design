package dev.nuvia.design.core

/**
 * Effect intent is explicit and independent of renderer capability.
 * A platform adapter applies the resolved values and reports its capabilities.
 */
enum class EffectFallback { SOLID_SURFACE, TRANSLUCENT_TINT }

data class SurfaceEffectSpec(
    val blurRadiusDp: Float = 0f,
    val opacity: Float = 1f,
    val fallback: EffectFallback = EffectFallback.SOLID_SURFACE,
) {
    init {
        require(blurRadiusDp.isFinite() && blurRadiusDp >= 0f)
        require(opacity.isFinite() && opacity in 0f..1f)
    }
}

data class RenderCapabilities(
    val supportsBlur: Boolean,
    val supportsTransparency: Boolean,
)

data class ResolvedSurfaceEffects(
    val blurRadiusDp: Float,
    val opacity: Float,
    val usedFallback: Boolean,
)

fun SurfaceEffectSpec.resolve(capabilities: RenderCapabilities): ResolvedSurfaceEffects {
    val blurAvailable = blurRadiusDp == 0f || capabilities.supportsBlur
    val transparencyAvailable = opacity == 1f || capabilities.supportsTransparency
    val canApplyRequestedEffects = blurAvailable && transparencyAvailable

    if (canApplyRequestedEffects) {
        return ResolvedSurfaceEffects(blurRadiusDp, opacity, usedFallback = false)
    }

    return when (fallback) {
        EffectFallback.SOLID_SURFACE ->
            ResolvedSurfaceEffects(blurRadiusDp = 0f, opacity = 1f, usedFallback = true)
        EffectFallback.TRANSLUCENT_TINT ->
            ResolvedSurfaceEffects(
                blurRadiusDp = if (blurAvailable) blurRadiusDp else 0f,
                opacity = if (transparencyAvailable) opacity else 1f,
                usedFallback = true,
            )
    }
}
