package io.nuvia.design.core

/**
 * Premium visual contracts (NUV-PIS-005): materials, backdrops, advanced
 * focus, render profiles and transitions. Platform-neutral values only;
 * they extend the existing token system (VisualTokens, ThemeAppearanceTokens,
 * EngineFocusTokens, AnimationTokens) instead of replacing it. The host
 * supplies capabilities and content; the engine never downloads, stores or
 * plays media, and never captures protected surfaces.
 */

/** How a surface material is intended to look before capability resolution. */
enum class EngineMaterialKind { SOLID, TRANSLUCENT, GLASS, FROSTED }

/**
 * Translucency / glass material intent.
 *
 * [blurRadiusDp] is a request, not a guarantee: when the renderer cannot
 * blur, [resolve] falls back to a translucent tint (or a solid surface when
 * transparency is also unavailable) and reports `usedFallback`. A panel
 * blur is never presented as a true cross-window backdrop blur.
 */
data class EngineMaterialTokens(
    val kind: EngineMaterialKind = EngineMaterialKind.GLASS,
    val opacity: Float = 0.72f,
    val blurRadiusDp: Float = 24f,
    val gradientIntensity: Float = 0.35f,
    val shadowElevationDp: Float = 12f,
    val luminousBorderWidthDp: Float = 1.5f,
    val luminousBorderAlpha: Float = 0.55f,
    val depthDp: Float = 8f,
    val adaptiveContrast: Boolean = true,
) {
    init {
        require(opacity.isFinite() && opacity in 0f..1f)
        require(blurRadiusDp.isFinite() && blurRadiusDp >= 0f)
        require(gradientIntensity.isFinite() && gradientIntensity in 0f..1f)
        require(shadowElevationDp.isFinite() && shadowElevationDp >= 0f)
        require(luminousBorderWidthDp.isFinite() && luminousBorderWidthDp >= 0f)
        require(luminousBorderAlpha.isFinite() && luminousBorderAlpha in 0f..1f)
        require(depthDp.isFinite() && depthDp >= 0f)
    }

    /** Material derived from the existing continuous appearance controls. */
    companion object {
        fun fromAppearance(appearance: ThemeAppearanceTokens): EngineMaterialTokens =
            EngineMaterialTokens(
                kind = when {
                    appearance.materialOpacity >= 1f -> EngineMaterialKind.SOLID
                    appearance.blurRadiusDp > 0f -> EngineMaterialKind.FROSTED
                    else -> EngineMaterialKind.TRANSLUCENT
                },
                opacity = appearance.materialOpacity,
                blurRadiusDp = appearance.blurRadiusDp,
            )
    }
}

data class ResolvedEngineMaterial(
    val kind: EngineMaterialKind,
    val opacity: Float,
    val blurRadiusDp: Float,
    val gradientIntensity: Float,
    val shadowElevationDp: Float,
    val luminousBorderWidthDp: Float,
    val luminousBorderAlpha: Float,
    val depthDp: Float,
    val adaptiveContrast: Boolean,
    val usedFallback: Boolean,
)

fun EngineMaterialTokens.resolve(capabilities: RenderCapabilities): ResolvedEngineMaterial {
    val wantsBlur = kind == EngineMaterialKind.GLASS || kind == EngineMaterialKind.FROSTED
    val blurApplied = if (wantsBlur && capabilities.supportsBlur) blurRadiusDp else 0f
    val opacityApplied = when {
        kind == EngineMaterialKind.SOLID -> 1f
        capabilities.supportsTransparency -> opacity
        else -> 1f
    }
    val resolvedKind = when {
        opacityApplied >= 1f -> EngineMaterialKind.SOLID
        blurApplied > 0f -> kind
        else -> EngineMaterialKind.TRANSLUCENT
    }
    return ResolvedEngineMaterial(
        kind = resolvedKind,
        opacity = opacityApplied,
        blurRadiusDp = blurApplied,
        gradientIntensity = gradientIntensity,
        shadowElevationDp = shadowElevationDp,
        luminousBorderWidthDp = luminousBorderWidthDp,
        luminousBorderAlpha = luminousBorderAlpha,
        depthDp = depthDp,
        adaptiveContrast = adaptiveContrast,
        usedFallback = resolvedKind != kind || blurApplied != blurRadiusDp && wantsBlur,
    )
}

/** Generic backdrop intent. Host content is supplied by the caller slot. */
enum class EngineBackdropKind { SOLID, GRADIENT, HOST_CONTENT }

data class EngineBackdropTokens(
    val kind: EngineBackdropKind = EngineBackdropKind.GRADIENT,
    val scrimAlpha: Float = 0.45f,
    val gradientIntensity: Float = 0.5f,
    val material: EngineMaterialTokens = EngineMaterialTokens(),
) {
    init {
        require(scrimAlpha.isFinite() && scrimAlpha in 0f..1f)
        require(gradientIntensity.isFinite() && gradientIntensity in 0f..1f)
    }
}

/**
 * Advanced, fully configurable TV focus. Focus stays visible without any
 * animation: when motion is reduced the duration becomes 0 while halo,
 * outline, scale and brightness keep their resolved values.
 */
data class EngineAdvancedFocusTokens(
    val haloWidthDp: Float = 6f,
    val haloAlpha: Float = 0.45f,
    val outlineWidthDp: Float = 3f,
    val focusedScale: Float = 1.06f,
    val elevationDp: Float = 16f,
    val brightnessBoost: Float = 0.08f,
    val animationDurationMs: Int = 150,
    val focusedColorArgb: Long? = null,
    val unfocusedColorArgb: Long? = null,
    val intensity: Float = 1f,
) {
    init {
        require(haloWidthDp.isFinite() && haloWidthDp >= 0f)
        require(haloAlpha.isFinite() && haloAlpha in 0f..1f)
        require(outlineWidthDp.isFinite() && outlineWidthDp >= 0f)
        require(focusedScale.isFinite() && focusedScale >= 1f)
        require(elevationDp.isFinite() && elevationDp >= 0f)
        require(brightnessBoost.isFinite() && brightnessBoost in 0f..1f)
        require(animationDurationMs >= 0)
        require(intensity.isFinite() && intensity in 0f..1f)
        listOfNotNull(focusedColorArgb, unfocusedColorArgb).forEach {
            require(it in 0L..0xFFFFFFFFL)
        }
    }

    fun resolve(reduceMotion: Boolean): EngineAdvancedFocusTokens =
        if (reduceMotion) copy(animationDurationMs = 0) else this

    /** Bridges to the existing focus contract; no second focus system. */
    fun toEngineFocusTokens(requestInitialFocus: Boolean = false): EngineFocusTokens =
        EngineFocusTokens(
            focusedScale = focusedScale,
            borderWidthDp = outlineWidthDp,
            animationDurationMs = animationDurationMs,
            requestInitialFocus = requestInitialFocus,
        )
}

/** Host-selected rendering tier. CUSTOM keeps caller values untouched. */
enum class EngineRenderProfile { REDUCED, BALANCED, ENRICHED, CUSTOM }

data class EngineRenderProfileTokens(
    val profile: EngineRenderProfile = EngineRenderProfile.BALANCED,
    val material: EngineMaterialTokens = EngineMaterialTokens(),
    val focus: EngineAdvancedFocusTokens = EngineAdvancedFocusTokens(),
    val backdrop: EngineBackdropTokens = EngineBackdropTokens(),
    val reduceMotion: Boolean = false,
) {
    /**
     * Resolves the tier against measured/declared capabilities. REDUCED drops
     * blur and expensive depth first; ENRICHED only enriches when the
     * renderer actually supports blur and transparency. CUSTOM is a
     * pass-through apart from capability fallback in [EngineMaterialTokens.resolve].
     */
    fun resolve(capabilities: RenderCapabilities): EngineRenderProfileTokens = when (profile) {
        EngineRenderProfile.REDUCED -> copy(
            material = material.copy(
                kind = EngineMaterialKind.TRANSLUCENT,
                blurRadiusDp = 0f,
                gradientIntensity = minOf(material.gradientIntensity, 0.15f),
                shadowElevationDp = minOf(material.shadowElevationDp, 4f),
                depthDp = 0f,
            ),
            focus = focus.resolve(reduceMotion = true),
            reduceMotion = true,
        )
        EngineRenderProfile.BALANCED -> copy(focus = focus.resolve(reduceMotion))
        EngineRenderProfile.ENRICHED -> copy(
            material = if (capabilities.supportsBlur && capabilities.supportsTransparency) {
                material.copy(
                    kind = EngineMaterialKind.FROSTED,
                    blurRadiusDp = maxOf(material.blurRadiusDp, 32f),
                    gradientIntensity = maxOf(material.gradientIntensity, 0.5f),
                )
            } else {
                material
            },
            focus = focus.resolve(reduceMotion),
        )
        EngineRenderProfile.CUSTOM -> copy(focus = focus.resolve(reduceMotion))
    }
}

enum class EngineTransitionKind { FADE, SLIDE, SCALE, FADE_SLIDE, NONE }

/** Reusable enter/exit transition intent, focus- and reduced-motion aware. */
data class EngineTransitionTokens(
    val kind: EngineTransitionKind = EngineTransitionKind.FADE_SLIDE,
    val durationMs: Int = 220,
    val slideFraction: Float = 0.04f,
    val scaleFrom: Float = 0.97f,
) {
    init {
        require(durationMs >= 0)
        require(slideFraction.isFinite() && slideFraction in 0f..1f)
        require(scaleFrom.isFinite() && scaleFrom in 0.5f..1f)
    }

    /** Reduced motion keeps state changes legible: instant, no slide/scale. */
    fun resolve(reduceMotion: Boolean): EngineTransitionTokens =
        if (reduceMotion) copy(kind = EngineTransitionKind.FADE, durationMs = 0, slideFraction = 0f, scaleFrom = 1f)
        else this

    companion object {
        fun fromAnimation(animation: AnimationTokens): EngineTransitionTokens =
            EngineTransitionTokens(
                durationMs = animation.screenTransitionDurationMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            ).resolve(animation.reduceMotion)
    }
}

/**
 * Picks the candidate foreground with the higher measured contrast ratio
 * against [backgroundArgb] (WCAG ratio via the existing [contrastRatio]).
 */
fun adaptiveForegroundArgb(backgroundArgb: Long, lightArgb: Long, darkArgb: Long): Long {
    fun opaque(argb: Long) = argb or 0xFF000000L
    return if (contrastRatio(opaque(lightArgb), opaque(backgroundArgb)) >=
        contrastRatio(opaque(darkArgb), opaque(backgroundArgb))
    ) lightArgb else darkArgb
}
