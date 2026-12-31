package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class PresentationCustomizationTokensTest {
    @Test
    fun tabPositionsBackgroundsAndTransparencyAreFullyConfigurable() {
        TabBarPlacement.entries.forEach { placement ->
            listOf(0f, 0.15f, 0.5f, 0.85f, 1f).forEach { opacity ->
                listOf(0xFF101820L, 0xFFFFFFFFL, 0xFF7A315CL, 0x00000000L).forEach { color ->
                    val tokens = TabPresentationTokens(
                        placement = placement, backgroundArgb = color,
                        backgroundOpacity = opacity, offsetXDp = 13f, offsetYDp = 27f,
                        widthDp = 480f, heightDp = 72f, cornerRadiusDp = 24f,
                    )
                    assertEquals(placement, tokens.placement)
                    assertEquals(opacity, tokens.backgroundOpacity)
                    assertEquals(color, tokens.backgroundArgb)
                }
            }
        }
    }

    @Test
    fun menuFixedAndFloatingModesKeepBackdropChoiceIndependent() {
        MenuPlacement.entries.forEach { placement ->
            MenuBackdropMode.entries.forEach { mode ->
                listOf(0f, 0.2f, 0.5f, 0.9f, 1f).forEach { opacity ->
                    val tokens = MenuPresentationTokens(
                        placement = placement, backdropMode = mode,
                        surfaceOpacity = opacity, blurRadiusDp = 36f,
                    )
                    assertEquals(placement, tokens.placement)
                    assertEquals(mode, tokens.backdropMode)
                    assertEquals(opacity, tokens.surfaceOpacity)
                }
            }
        }
    }

    @Test
    fun blurAndTransparencyResolveAcrossAllMenuModesAndRendererCapabilities() {
        MenuBackdropMode.entries.forEach { mode ->
            listOf(0f, 0.25f, 0.6f, 1f).forEach { opacity ->
                listOf(false, true).forEach { available ->
                    val resolved = MenuPresentationTokens(
                        backdropMode = mode, surfaceOpacity = opacity, blurRadiusDp = 42f,
                    ).resolve(available)
                    if (mode == MenuBackdropMode.BLURRED_PREVIEW && !available) {
                        assertEquals(MenuBackdropMode.OPAQUE, resolved.effectiveBackdropMode)
                        assertEquals(1f, resolved.effectiveOpacity)
                        assertTrue(resolved.usedFallback)
                    } else {
                        assertEquals(mode, resolved.effectiveBackdropMode)
                        assertEquals(if (mode == MenuBackdropMode.OPAQUE) 1f else opacity, resolved.effectiveOpacity)
                        assertFalse(resolved.usedFallback)
                    }
                    assertEquals(if (resolved.effectiveBackdropMode == MenuBackdropMode.BLURRED_PREVIEW) 42f else 0f,
                        resolved.effectiveBlurRadiusDp)
                }
            }
        }
    }

    @Test
    fun menuTextAndFocusMeetAaAfterFinalSurfaceCompositionOnVariedBackgrounds() {
        val backgrounds = listOf(
            0xFF000000L, 0xFFFFFFFFL, 0xFF777777L, 0xFF202A44L,
            0xFFE6D7C3L, 0xFF008577L, 0xFFAA3377L,
        )
        val surfaces = listOf(0xFF142033L, 0xFFFFFFFFL, 0xFFDA6A32L, 0x00112233L)
        listOf(0f, 0.15f, 0.5f, 0.85f, 1f).forEach { opacity ->
            backgrounds.forEach { background ->
                surfaces.forEach { surface ->
                    val final = compositePresentationColor(surface, background, opacity)
                    val opaque = if (((final ushr 24) and 0xFF) == 0xFFL) final
                        else compositePresentationColor(final, 0xFF000000L, 1f)
                    val colors = MenuPresentationTokens(
                        surfaceArgb = surface, surfaceOpacity = opacity,
                        textArgb = 0xFF888888L, focusArgb = 0xFF00A0FFL,
                    ).resolveAccessibleColors(opaque)
                    assertTrue(contrastRatio(colors.textArgb, opaque) >= 4.5)
                    assertTrue(contrastRatio(colors.focusArgb, opaque) >= 4.5)
                }
            }
        }
    }

    @Test
    fun invalidPresentationValuesAreRejected() {
        assertFailsWith<IllegalArgumentException> { TabPresentationTokens(backgroundOpacity = 1.1f) }
        assertFailsWith<IllegalArgumentException> { TabPresentationTokens(widthDp = -1f) }
        assertFailsWith<IllegalArgumentException> { MenuPresentationTokens(surfaceOpacity = -0.1f) }
        assertFailsWith<IllegalArgumentException> { MenuPresentationTokens(blurRadiusDp = 101f) }
        assertFailsWith<IllegalArgumentException> { MenuPresentationTokens(widthDp = 0f) }
    }
}
