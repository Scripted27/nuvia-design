package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class TypographyCustomizationTokensTest {
    @Test
    fun fontCatalogueOffersBroadSystemFamilyChoice() {
        assertTrue(FontFamilyCatalog.options.size >= 14)
        assertEquals(
            setOf("sans-serif", "sans-serif-condensed", "serif", "monospace", "casual", "cursive"),
            FontFamilyCatalog.options.map { it.id }.toSet().intersect(
                setOf("sans-serif", "sans-serif-condensed", "serif", "monospace", "casual", "cursive"),
            ),
        )
        FontFamilyCatalog.options.forEach { option ->
            assertTrue(option.id.isNotBlank())
            assertTrue(option.label.isNotBlank())
            assertEquals(option, FontFamilyCatalog.find(option.id))
        }
    }

    @Test
    fun acceptsMultipleWeightsAndSizesWithoutLosingFamilyOrColour() {
        val weights = (100..900 step 100)
        val sizes = listOf(8f, 10f, 12f, 16f, 20f, 24f, 32f, 48f, 64f, 96f)
        FontFamilyCatalog.options.forEach { family ->
            weights.forEach { weight ->
                sizes.forEach { size ->
                    val tokens = TypographyCustomizationTokens(
                        fontFamilyId = family.id,
                        textColorArgb = 0xFF42A5F5L,
                        fontWeight = weight,
                        fontSizeSp = size,
                    )
                    assertEquals(family.id, tokens.fontFamilyId)
                    assertEquals(weight, tokens.fontWeight)
                    assertEquals(size, tokens.fontSizeSp)
                }
            }
        }
    }

    @Test
    fun resolvesReadableTextAcrossLightDarkAndIntermediateBackgrounds() {
        val backgrounds = listOf(
            0xFF000000L, 0xFFFFFFFFL, 0xFF777777L, 0xFF202A44L,
            0xFFE6D7C3L, 0xFF008577L, 0xFFAA3377L, 0xFFBDBDBDL,
        )
        val requestedText = listOf(
            0xFF000000L, 0xFFFFFFFFL, 0xFFFF0000L, 0xFF00FF00L,
            0xFF0000FFL, 0xFF777777L, 0x6642A5F5L,
        )
        val appearances = listOf(
            ThemeAppearanceTokens(),
            ThemeAppearanceTokens(lightDarkBalance = 0.2f, brightness = -0.2f, contrast = 1.4f, colorIntensity = 1.5f),
            ThemeAppearanceTokens(lightDarkBalance = 0.8f, brightness = 0.2f, contrast = 0.7f, colorIntensity = 0.5f),
            ThemeAppearanceTokens(materialOpacity = 0.35f, brightness = 0.1f, colorIntensity = 1.8f),
            ThemeAppearanceTokens(blurRadiusDp = 22f, materialOpacity = 0.9f, lightDarkBalance = 0.65f),
        )
        backgrounds.forEach { background ->
            requestedText.forEach { foreground ->
                appearances.forEach { appearance ->
                    val tokens = TypographyCustomizationTokens(textColorArgb = foreground)
                    val resolved = tokens.resolveTextColor(background, appearance)
                    assertEquals(0xFFL, (resolved ushr 24) and 0xFFL)
                    assertTrue(
                        "Contrast below 4.5:1 for fg=$foreground bg=$background appearance=$appearance",
                        contrastRatio(resolved, background) >= 4.5,
                    )
                }
            }
        }
    }

    @Test
    fun retainsRequestedColourWhenItAlreadyPassesContrast() {
        val requested = 0xFF000000L
        val resolved = TypographyCustomizationTokens(textColorArgb = requested)
            .resolveTextColor(0xFFFFFFFFL)
        assertEquals(requested, resolved)
    }

    @Test
    fun rejectsInvalidTypographyControlsAndNonOpaqueContrastBackgrounds() {
        assertFailsWith<IllegalArgumentException> {
            TypographyCustomizationTokens(fontWeight = 650)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            TypographyCustomizationTokens(fontSizeSp = 7f)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            TypographyCustomizationTokens(fontFamilyId = "not-in-catalog")
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            TypographyCustomizationTokens().resolveTextColor(0x80112233L)
        }
    }
}
