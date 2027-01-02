package io.nuvia.design.ui

import io.nuvia.design.core.contrastRatio
import io.nuvia.design.core.resolveAccessibleTextColor
import io.nuvia.design.core.resolve
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineBackdropMenuTest {
    @Test
    fun menuTextMeetsAaAgainstTheSuppliedFinalOpaqueSurface() {
        val backgrounds = listOf(
            0xFF000000L, 0xFFFFFFFFL, 0xFF777777L,
            0xFF142238L, 0xFFE6D7C3L, 0xFF008577L,
            0xFFAA3377L, 0xFF315D70L,
        )
        val requested = listOf(0xFF888888L, 0xFF00A0FFL, 0xFFFFC857L, 0xFFFFFFFFL)
        backgrounds.forEach { background ->
            requested.forEach { foreground ->
                val resolved = resolveAccessibleTextColor(foreground, background, 4.5f)
                assertTrue(
                    "contrast below AA for fg=$resolved bg=$background",
                    contrastRatio(resolved, background) >= 4.5,
                )
            }
        }
    }

    @Test
    fun opaqueMenuFallbackRemainsOpaqueAndDoesNotMutateRequestedOpacity() {
        val requestedOpacity = 0.42f
        val tokens = io.nuvia.design.core.MenuPresentationTokens(
            backdropMode = io.nuvia.design.core.MenuBackdropMode.BLURRED_PREVIEW,
            surfaceOpacity = requestedOpacity,
            blurRadiusDp = 22f,
        )
        val resolved = tokens.resolve(hasBackdropRenderer = false)
        assertTrue(resolved.usedFallback)
        assertTrue(resolved.effectiveOpacity == 1f)
        assertTrue(tokens.surfaceOpacity == requestedOpacity)
    }
}
