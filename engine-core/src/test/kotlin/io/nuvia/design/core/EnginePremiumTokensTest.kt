package io.nuvia.design.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnginePremiumTokensTest {

    @Test
    fun glassFallsBackToTranslucentWithoutBlurSupport() {
        val resolved = EngineMaterialTokens(kind = EngineMaterialKind.GLASS, blurRadiusDp = 24f)
            .resolve(RenderCapabilities(supportsBlur = false, supportsTransparency = true))
        assertEquals(EngineMaterialKind.TRANSLUCENT, resolved.kind)
        assertEquals(0f, resolved.blurRadiusDp, 0f)
        assertTrue(resolved.usedFallback)
    }

    @Test
    fun glassFallsBackToSolidWithoutTransparency() {
        val resolved = EngineMaterialTokens(kind = EngineMaterialKind.FROSTED)
            .resolve(RenderCapabilities(supportsBlur = true, supportsTransparency = false))
        assertEquals(EngineMaterialKind.SOLID, resolved.kind)
        assertEquals(1f, resolved.opacity, 0f)
        assertTrue(resolved.usedFallback)
    }

    @Test
    fun glassKeptWhenRendererSupportsEffects() {
        val resolved = EngineMaterialTokens(kind = EngineMaterialKind.GLASS, blurRadiusDp = 18f)
            .resolve(RenderCapabilities(supportsBlur = true, supportsTransparency = true))
        assertEquals(EngineMaterialKind.GLASS, resolved.kind)
        assertEquals(18f, resolved.blurRadiusDp, 0f)
        assertFalse(resolved.usedFallback)
    }

    @Test
    fun materialFromAppearanceExtendsExistingControls() {
        assertEquals(
            EngineMaterialKind.SOLID,
            EngineMaterialTokens.fromAppearance(ThemeAppearanceTokens(materialOpacity = 1f)).kind,
        )
        assertEquals(
            EngineMaterialKind.FROSTED,
            EngineMaterialTokens.fromAppearance(
                ThemeAppearanceTokens(materialOpacity = 0.6f, blurRadiusDp = 20f),
            ).kind,
        )
    }

    @Test
    fun reducedProfileDropsBlurAndMotion() {
        val resolved = EngineRenderProfileTokens(profile = EngineRenderProfile.REDUCED)
            .resolve(RenderCapabilities(supportsBlur = true, supportsTransparency = true))
        assertEquals(0f, resolved.material.blurRadiusDp, 0f)
        assertTrue(resolved.reduceMotion)
        assertEquals(0, resolved.focus.animationDurationMs)
        // Focus remains visible without animation.
        assertTrue(resolved.focus.haloWidthDp > 0f)
        assertTrue(resolved.focus.outlineWidthDp > 0f)
    }

    @Test
    fun enrichedProfileOnlyEnrichesWithCapability() {
        val capable = EngineRenderProfileTokens(profile = EngineRenderProfile.ENRICHED)
            .resolve(RenderCapabilities(supportsBlur = true, supportsTransparency = true))
        assertEquals(EngineMaterialKind.FROSTED, capable.material.kind)
        val incapable = EngineRenderProfileTokens(profile = EngineRenderProfile.ENRICHED)
            .resolve(RenderCapabilities(supportsBlur = false, supportsTransparency = true))
        assertEquals(EngineMaterialKind.GLASS, incapable.material.kind)
    }

    @Test
    fun customProfilePassesCallerValuesThrough() {
        val custom = EngineRenderProfileTokens(
            profile = EngineRenderProfile.CUSTOM,
            material = EngineMaterialTokens(opacity = 0.5f, blurRadiusDp = 7f),
        ).resolve(RenderCapabilities(supportsBlur = true, supportsTransparency = true))
        assertEquals(0.5f, custom.material.opacity, 0f)
        assertEquals(7f, custom.material.blurRadiusDp, 0f)
    }

    @Test
    fun reducedMotionTransitionIsInstant() {
        val resolved = EngineTransitionTokens().resolve(reduceMotion = true)
        assertEquals(0, resolved.durationMs)
        assertEquals(0f, resolved.slideFraction, 0f)
        assertEquals(1f, resolved.scaleFrom, 0f)
    }

    @Test
    fun adaptiveForegroundPicksHigherContrast() {
        assertEquals(
            0xFFFFFFFFL,
            adaptiveForegroundArgb(0xFF101318L, 0xFFFFFFFFL, 0xFF000000L),
        )
        assertEquals(
            0xFF000000L,
            adaptiveForegroundArgb(0xFFF6F7F9L, 0xFFFFFFFFL, 0xFF000000L),
        )
    }

    @Test
    fun advancedFocusBridgesToExistingFocusTokens() {
        val bridged = EngineAdvancedFocusTokens(focusedScale = 1.1f, outlineWidthDp = 4f)
            .toEngineFocusTokens(requestInitialFocus = true)
        assertEquals(1.1f, bridged.focusedScale, 0f)
        assertEquals(4f, bridged.borderWidthDp, 0f)
        assertTrue(bridged.requestInitialFocus)
    }
}
