package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class EngineMediaContractsTest {

    @Test
    fun mediaTokensReducedMotionDisablesAnimationAndScale() {
        val tokens = EngineMediaTokens(reduceMotion = true)
        assertEquals(0, tokens.effectiveAnimationDurationMs)
        assertEquals(1f, tokens.scaleFor(focused = true, enabled = true))
        val normal = EngineMediaTokens()
        assertEquals(150, normal.effectiveAnimationDurationMs)
        assertTrue(normal.scaleFor(focused = true, enabled = true) > 1f)
        assertEquals(1f, normal.scaleFor(focused = true, enabled = false))
    }

    @Test
    fun aspectRatioRejectsNonPositive() {
        assertFailsWith<IllegalArgumentException> { EngineAspectRatio(16f, 0f) }
    }

    @Test
    fun aspectRatiosAreExact() {
        assertEquals(16f / 9f, EngineAspectRatio.WIDESCREEN_16_9.ratio, 0.0001f)
        assertEquals(4f / 3f, EngineAspectRatio.STANDARD_4_3.ratio, 0.0001f)
    }

    @Test
    fun adaptiveHeroHeightScalesAndCaps() {
        // 720p logical 540dp tall, 1080p 1080dp, tall viewport capped.
        assertTrue(adaptiveHeroHeightDp(540f) < 520f)
        assertEquals(520f, adaptiveHeroHeightDp(1080f))
        assertEquals(520f, adaptiveHeroHeightDp(2160f))
        assertEquals(220f, adaptiveHeroHeightDp(300f))
    }

    @Test
    fun viewportClassesCover720p1080p4kLogicalWidths() {
        assertEquals(EngineViewportClass.COMPACT, viewportClassForWidthDp(960f - 1f))
        assertEquals(EngineViewportClass.MEDIUM, viewportClassForWidthDp(1280f))
        assertEquals(EngineViewportClass.EXPANDED, viewportClassForWidthDp(1920f))
    }

    @Test
    fun heroColorDefaultsPreservePreviousPresentation() {
        val colors = HeroColorTokens()
        assertEquals(0xFF101722, colors.containerArgb)
        assertEquals(0xFF9BE5D4, colors.accentArgb)
    }

    @Test
    fun mediaStatesAndSurfaceKindsAreHostDrivenVocabulary() {
        assertEquals(7, EngineMediaState.entries.size)
        assertEquals(4, EngineMediaSurfaceKind.entries.size)
    }
}
