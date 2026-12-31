package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class VisualTokensTest {
    @Test
    fun lightAndDarkPalettesAreDistinctAndResolveSystemMode() {
        assertNotEquals(ColorPalettes.light, ColorPalettes.dark)
        assertEquals(ColorPalettes.light, ColorPalettes.resolve(ThemeMode.SYSTEM, false))
        assertEquals(ColorPalettes.dark, ColorPalettes.resolve(ThemeMode.SYSTEM, true))
        assertEquals(ColorPalettes.light, ColorPalettes.resolve(ThemeMode.LIGHT, true))
        assertEquals(ColorPalettes.dark, ColorPalettes.resolve(ThemeMode.DARK, false))
    }

    @Test
    fun palettesContainUnsignedArgbValues() {
        val palette = ColorPalettes.dark
        assertTrue(palette.background in 0L..0xFFFFFFFFL)
        assertTrue(palette.focus in 0L..0xFFFFFFFFL)
        assertFailsWith<IllegalArgumentException> {
            palette.copy(primary = -1L)
        }
        assertFailsWith<IllegalArgumentException> {
            palette.copy(primary = 0x1_0000_0000L)
        }
    }

    @Test
    fun spacingDefaultsFollowMonotonicScale() {
        val spacing = SpacingTokens()
        assertEquals(2f, spacing.xxs)
        assertEquals(4f, spacing.xs)
        assertEquals(8f, spacing.sm)
        assertEquals(12f, spacing.md)
        assertEquals(16f, spacing.lg)
        assertEquals(24f, spacing.xl)
        assertEquals(32f, spacing.xxl)
        assertEquals(48f, spacing.xxxl)
    }

    @Test
    fun spacingRejectsNegativeNonFiniteAndUnorderedValues() {
        assertFailsWith<IllegalArgumentException> { SpacingTokens(xs = -1f) }
        assertFailsWith<IllegalArgumentException> { SpacingTokens(md = Float.NaN) }
        assertFailsWith<IllegalArgumentException> { SpacingTokens(lg = 7f) }
    }

    @Test
    fun typographyDefaultsHaveReadableLineHeights() {
        val type = TypographyTokens()
        assertEquals(12f, type.captionSizeSp)
        assertEquals(16f, type.bodySizeSp)
        assertEquals(20f, type.subtitleSizeSp)
        assertEquals(28f, type.titleSizeSp)
        assertEquals(36f, type.displaySizeSp)
        assertTrue(type.bodyLineHeightSp >= type.bodySizeSp)
        assertTrue(type.titleLineHeightSp >= type.titleSizeSp)
    }

    @Test
    fun typographyRejectsInvalidSizesAndLineHeights() {
        assertFailsWith<IllegalArgumentException> { TypographyTokens(bodySizeSp = 0f) }
        assertFailsWith<IllegalArgumentException> { TypographyTokens(titleSizeSp = 18f, subtitleSizeSp = 20f, displaySizeSp = 17f) }
        assertFailsWith<IllegalArgumentException> { TypographyTokens(bodyLineHeightSp = 12f) }
        assertFailsWith<IllegalArgumentException> { TypographyTokens(titleLineHeightSp = Float.POSITIVE_INFINITY) }
    }

    @Test
    fun visualTokensCanOverrideEverySemanticGroup() {
        val custom = VisualTokens(
            spacing = SpacingTokens(lg = 18f, xl = 26f, xxl = 34f, xxxl = 50f),
            typography = TypographyTokens(titleSizeSp = 30f, titleLineHeightSp = 38f),
        )
        assertEquals(18f, custom.spacing.lg)
        assertEquals(30f, custom.typography.titleSizeSp)
        assertEquals(ColorPalettes.light, custom.colorsFor(ThemeMode.SYSTEM, false))
    }
}
