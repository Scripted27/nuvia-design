package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class ThemeAppearanceTokensTest {
    @Test
    fun blurAndGlassToMatteOpacityApplyToAnyColor() {
        val colors = listOf(0xFF2457A7L, 0xFFE6EAF1L, 0xFF101318L, 0xFFDA6A32L)
        val glass = ThemeAppearanceTokens(blurRadiusDp = 28f, materialOpacity = 0.18f)
        val matte = ThemeAppearanceTokens(blurRadiusDp = 0f, materialOpacity = 1f)
        colors.forEach { color ->
            assertEquals(0x2DL, (glass.applyToColor(color).argb ushr 24) and 0xFFL)
            assertEquals(0xFFL, (matte.applyToColor(color).argb ushr 24) and 0xFFL)
            assertEquals(28f, glass.applyToColor(color).blurRadiusDp)
        }
    }

    @Test
    fun fiveIndependentSlidersAcceptIntermediatePositions() {
        val positions = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        positions.forEach { p ->
            val tokens = ThemeAppearanceTokens(
                blurRadiusDp = p * 80f,
                materialOpacity = p,
                lightDarkBalance = p,
                brightness = p * 2f - 1f,
                contrast = p * 2f,
                colorIntensity = p * 2f,
            )
            assertEquals(p * 80f, tokens.blurRadiusDp)
            assertEquals(p, tokens.materialOpacity)
            assertEquals(p, tokens.lightDarkBalance)
            assertEquals(p * 2f - 1f, tokens.brightness)
            assertEquals(p * 2f, tokens.contrast)
            assertEquals(p * 2f, tokens.colorIntensity)
        }
    }

    @Test
    fun brightnessContrastAndColorIntensityChangeSeveralPaletteColors() {
        val colors = listOf(0xFF2457A7L, 0xFFE6EAF1L, 0xFFDA6A32L, 0xFF27845AL)
        val baseline = ThemeAppearanceTokens()
        val adjusted = ThemeAppearanceTokens(brightness = 0.22f, contrast = 1.35f, colorIntensity = 1.6f)
        colors.forEach { color ->
            assertNotEquals(baseline.applyToColor(color).argb, adjusted.applyToColor(color).argb)
        }
    }

    @Test
    fun lightDarkBalanceIsContinuousRatherThanBinary() {
        val color = 0xFF7890AAL
        val values = listOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f)
            .map { ThemeAppearanceTokens(lightDarkBalance = it).applyToColor(color).argb }
        assertEquals(6, values.distinct().size)
    }

    @Test
    fun transparencyAndBlurAreIndependentAndComposable() {
        val color = 0xFF456789L
        val transparentSharp = ThemeAppearanceTokens(blurRadiusDp = 0f, materialOpacity = 0.2f)
        val opaqueBlurred = ThemeAppearanceTokens(blurRadiusDp = 36f, materialOpacity = 1f)
        assertEquals(0x33L, (transparentSharp.applyToColor(color).argb ushr 24) and 0xFFL)
        assertEquals(0xFFL, (opaqueBlurred.applyToColor(color).argb ushr 24) and 0xFFL)
        assertEquals(0f, transparentSharp.applyToColor(color).blurRadiusDp)
        assertEquals(36f, opaqueBlurred.applyToColor(color).blurRadiusDp)
    }

    @Test
    fun invalidSliderValuesAndColorsAreRejected() {
        assertFailsWith<IllegalArgumentException> { ThemeAppearanceTokens(blurRadiusDp = -1f) }
        assertFailsWith<IllegalArgumentException> { ThemeAppearanceTokens(materialOpacity = 1.1f) }
        assertFailsWith<IllegalArgumentException> { ThemeAppearanceTokens(lightDarkBalance = Float.NaN) }
        assertFailsWith<IllegalArgumentException> { ThemeAppearanceTokens(brightness = 1.1f) }
        assertFailsWith<IllegalArgumentException> { ThemeAppearanceTokens(contrast = -0.1f) }
        assertFailsWith<IllegalArgumentException> { ThemeAppearanceTokens(colorIntensity = 2.1f) }
        assertFailsWith<IllegalArgumentException> { ThemeAppearanceTokens().applyToColor(-1L) }
    }
}
