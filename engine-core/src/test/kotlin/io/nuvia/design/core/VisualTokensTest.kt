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
    fun defaultPalettesMeetAaContrastForTextAndOutline() {
        // Regression: light outline measured 4.16:1 on surface (< AA 4.5:1).
        for (palette in listOf(ColorPalettes.light, ColorPalettes.dark)) {
            assertTrue(contrastRatio(palette.text, palette.surface) >= 4.5)
            assertTrue(contrastRatio(palette.secondaryText, palette.surface) >= 4.5)
            assertTrue(contrastRatio(palette.outline, palette.surface) >= 4.5)
            assertTrue(contrastRatio(palette.outline, palette.background) >= 4.5)
            assertTrue(contrastRatio(palette.focus, palette.surface) >= 4.5)
        }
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
    @Test
    fun componentTokensProvideCentralizedTabAndPanelGeometry() {
        val components = ComponentTokens()
        assertEquals(18f, components.tabCornerRadiusDp)
        assertEquals(4f, components.tabItemSpacingDp)
        assertEquals(20f, components.tabHorizontalPaddingDp)
        assertEquals(12f, components.tabVerticalPaddingDp)
        assertEquals(1f, components.tabBorderWidthDp)
        assertEquals(2f, components.tabFocusedBorderWidthDp)
        assertEquals(1f, components.panelBorderWidthDp)
        assertEquals(24f, components.panelContentPaddingDp)
    }

    @Test
    fun componentTokensAllowClientOverrides() {
        val components = ComponentTokens(
            tabCornerRadiusDp = 22f,
            tabItemSpacingDp = 8f,
            tabHorizontalPaddingDp = 24f,
            tabVerticalPaddingDp = 14f,
            tabBorderWidthDp = 1.5f,
            tabFocusedBorderWidthDp = 3f,
            panelBorderWidthDp = 2f,
            panelContentPaddingDp = 28f,
        )
        assertEquals(22f, components.tabCornerRadiusDp)
        assertEquals(8f, components.tabItemSpacingDp)
        assertEquals(24f, components.tabHorizontalPaddingDp)
        assertEquals(14f, components.tabVerticalPaddingDp)
        assertEquals(1.5f, components.tabBorderWidthDp)
        assertEquals(3f, components.tabFocusedBorderWidthDp)
        assertEquals(2f, components.panelBorderWidthDp)
        assertEquals(28f, components.panelContentPaddingDp)
    }

    @Test
    fun componentTokensRejectInvalidGeometry() {
        assertFailsWith<IllegalArgumentException> { ComponentTokens(tabCornerRadiusDp = Float.NaN) }
        assertFailsWith<IllegalArgumentException> { ComponentTokens(tabItemSpacingDp = -1f) }
        assertFailsWith<IllegalArgumentException> { ComponentTokens(panelContentPaddingDp = Float.POSITIVE_INFINITY) }
        assertFailsWith<IllegalArgumentException> {
            ComponentTokens(tabBorderWidthDp = 2f, tabFocusedBorderWidthDp = 1f)
        }
    }

}
