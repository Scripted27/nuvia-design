package io.nuvia.design.ui

import io.nuvia.design.core.ColorPalettes
import io.nuvia.design.core.ThemeAppearanceTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemeAppearanceAdapterTest {
    @Test
    fun appearanceControlsTransformEveryLightPaletteRole() {
        val appearance = ThemeAppearanceTokens(materialOpacity = 0.4f, brightness = 0.12f, contrast = 1.2f, colorIntensity = 1.3f)
        val adjusted = ColorPalettes.light.withAppearance(appearance)
        listOf(
            ColorPalettes.light.background to adjusted.background,
            ColorPalettes.light.surface to adjusted.surface,
            ColorPalettes.light.elevatedSurface to adjusted.elevatedSurface,
            ColorPalettes.light.primary to adjusted.primary,
            ColorPalettes.light.onPrimary to adjusted.onPrimary,
            ColorPalettes.light.text to adjusted.text,
            ColorPalettes.light.secondaryText to adjusted.secondaryText,
            ColorPalettes.light.outline to adjusted.outline,
            ColorPalettes.light.focus to adjusted.focus,
        ).forEach { (before, after) ->
            assertNotEquals(before, after)
            assertEquals(0x66L, (after ushr 24) and 0xFFL)
        }
    }

    @Test
    fun appearanceControlsTransformEveryDarkPaletteRole() {
        val appearance = ThemeAppearanceTokens(materialOpacity = 0.72f, brightness = -0.08f, contrast = 0.85f, colorIntensity = 1.4f)
        val adjusted = ColorPalettes.dark.withAppearance(appearance)
        val originals = listOf(
            ColorPalettes.dark.background, ColorPalettes.dark.surface,
            ColorPalettes.dark.elevatedSurface, ColorPalettes.dark.primary,
            ColorPalettes.dark.onPrimary, ColorPalettes.dark.text,
            ColorPalettes.dark.secondaryText, ColorPalettes.dark.outline,
            ColorPalettes.dark.focus,
        )
        val outputs = listOf(
            adjusted.background, adjusted.surface, adjusted.elevatedSurface,
            adjusted.primary, adjusted.onPrimary, adjusted.text,
            adjusted.secondaryText, adjusted.outline, adjusted.focus,
        )
        originals.zip(outputs).forEach { (before, after) ->
            assertNotEquals(before, after)
            assertEquals(0xB7L, (after ushr 24) and 0xFFL)
        }
    }

    @Test
    fun customColorsAlsoReceiveTheSameAppearanceControls() {
        val custom = ColorPalettes.light.copy(
            background = 0xFFDA6A32L,
            surface = 0xFF27845AL,
            primary = 0xFF456789L,
        )
        val adjusted = custom.withAppearance(ThemeAppearanceTokens(materialOpacity = 0.25f, brightness = 0.2f))
        assertEquals(0x3FL, (adjusted.background ushr 24) and 0xFFL)
        assertEquals(0x3FL, (adjusted.surface ushr 24) and 0xFFL)
        assertEquals(0x3FL, (adjusted.primary ushr 24) and 0xFFL)
    }
}
