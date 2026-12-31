package io.nuvia.design.ui

import androidx.compose.ui.graphics.Color
import io.nuvia.design.core.ColorPalettes
import io.nuvia.design.core.SpacingTokens
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.core.TypographyTokens
import io.nuvia.design.core.VisualTokens
import org.junit.Assert.assertEquals
import org.junit.Test

class VisualTokenAdapterTest {
    @Test
    fun semanticPaletteMapsToMaterialColorRoles() {
        val palette = ColorPalettes.dark
        val scheme = palette.toComposeColorScheme(darkTheme = true)
        assertEquals(Color(palette.primary.toInt()), scheme.primary)
        assertEquals(Color(palette.background.toInt()), scheme.background)
        assertEquals(Color(palette.surface.toInt()), scheme.surface)
        assertEquals(Color(palette.text.toInt()), scheme.onSurface)
        assertEquals(Color(palette.outline.toInt()), scheme.outline)
        assertEquals(Color(palette.focus.toInt()), scheme.secondary)
    }

    @Test
    fun visualThemeResolvesSystemAndExplicitModes() {
        val tokens = VisualTokens()
        assertEquals(tokens.darkColors, tokens.colorsFor(ThemeMode.SYSTEM, true))
        assertEquals(tokens.lightColors, tokens.colorsFor(ThemeMode.SYSTEM, false))
        assertEquals(tokens.lightColors, tokens.colorsFor(ThemeMode.LIGHT, true))
        assertEquals(tokens.darkColors, tokens.colorsFor(ThemeMode.DARK, false))
    }

    @Test
    fun typographyScaleMapsToMaterialTextStyles() {
        val typography = TypographyTokens(bodySizeSp = 17f, bodyLineHeightSp = 26f, titleSizeSp = 29f, titleLineHeightSp = 37f).toComposeTypography()
        assertEquals(17f, typography.bodyLarge.fontSize.value)
        assertEquals(26f, typography.bodyLarge.lineHeight.value)
        assertEquals(29f, typography.titleLarge.fontSize.value)
        assertEquals(37f, typography.titleLarge.lineHeight.value)
    }

    @Test
    fun spacingOverridesRemainAvailableToSharedComponentDefaults() {
        val spacing = SpacingTokens(xs = 6f, sm = 10f, lg = 18f, xl = 28f)
        assertEquals(6f, spacing.xs)
        assertEquals(10f, spacing.sm)
        assertEquals(18f, spacing.lg)
        assertEquals(28f, spacing.xl)
    }
}
