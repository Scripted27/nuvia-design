package io.nuvia.design.ui

import androidx.compose.ui.graphics.Color
import io.nuvia.design.core.ColorPaletteTokens
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineThemeColorSchemeTest {
    private val palette = ColorPaletteTokens(
        background = 0xFF101318L,
        surface = 0xFF191E26L,
        elevatedSurface = 0xFF242B36L,
        primary = 0xFF9CC2FFL,
        onPrimary = 0xFF102F60L,
        text = 0xFFE6EAF1L,
        secondaryText = 0xFFB7C0CFL,
        outline = 0xFF8793A5L,
        focus = 0xFF78D7C2L,
    )

    @Test
    fun darkPaletteUsesDarkMaterialColorScheme() {
        val scheme = palette.toComposeColorScheme(darkTheme = true)

        assertEquals(Color(0xFF9CC2FF), scheme.primary)
        assertEquals(Color(0xFF101318), scheme.background)
        assertEquals(Color(0xFF191E26), scheme.surface)
    }

    @Test
    fun lightPaletteUsesLightMaterialColorScheme() {
        val light = palette.copy(
            background = 0xFFF6F7F9L,
            surface = 0xFFFFFFFFL,
            primary = 0xFF2457A7L,
        )
        val scheme = light.toComposeColorScheme(darkTheme = false)

        assertEquals(Color(0xFF2457A7), scheme.primary)
        assertEquals(Color(0xFFF6F7F9), scheme.background)
        assertEquals(Color(0xFFFFFFFF), scheme.surface)
    }
}
