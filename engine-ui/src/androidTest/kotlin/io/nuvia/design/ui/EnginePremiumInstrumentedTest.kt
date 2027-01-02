package io.nuvia.design.ui

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineAdvancedFocusTokens
import io.nuvia.design.core.EngineBackdropKind
import io.nuvia.design.core.EngineBackdropTokens
import io.nuvia.design.core.EngineMaterialKind
import io.nuvia.design.core.EngineMaterialTokens
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.EngineTransitionTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Premium layer validation (NUV-PIS-005, lot I) on the CI Android TV
 * emulator: profiles, materials with honest fallback, host backdrop,
 * advanced focus by D-pad, reduced-motion transition, size/density matrix,
 * long texts, light/dark themes. Composition time and heap are measured
 * and logged as observed on the emulator only — no hardware claim.
 */
class EnginePremiumInstrumentedTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun premiumMatrixDisplaysAcrossProfilesSizesAndThemes() {
        val startedNs = System.nanoTime()
        compose.setContent {
            Column(Modifier.fillMaxSize()) {
                // 720p / 1080p / 4K logical widths at TV densities.
                listOf(1280 to 1f, 1920 to 1.5f, 3840 to 2f).forEachIndexed { index, (widthPx, density) ->
                    CompositionLocalProvider(LocalDensity provides Density(density)) {
                        EngineTheme(
                            tokens = DesignTokens(
                                themeMode = if (index % 2 == 0) ThemeMode.DARK else ThemeMode.LIGHT,
                            ),
                            renderProfile = EngineRenderProfileTokens(
                                profile = EngineRenderProfile.entries[index],
                            ),
                        ) {
                            EngineBackdrop(
                                modifier = Modifier.size(width = (widthPx / density).dp, height = 120.dp),
                                tokens = EngineBackdropTokens(kind = EngineBackdropKind.HOST_CONTENT),
                                hostContent = {
                                    Box(Modifier.fillMaxSize().semantics {
                                        contentDescription = "hote-$index"
                                    })
                                },
                            ) {
                                EngineMaterialSurface(
                                    material = EngineMaterialTokens(kind = EngineMaterialKind.GLASS),
                                    // Force the no-blur fallback path too.
                                    capabilities = RenderCapabilities(
                                        supportsBlur = index != 0,
                                        supportsTransparency = true,
                                    ),
                                    contentDescription = "verre-$index",
                                ) {
                                    Text(
                                        "Texte long de validation premium ".repeat(4),
                                        Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        for (index in 0..2) {
            compose.onNodeWithContentDescription("hote-$index").assertIsDisplayed()
            compose.onNodeWithContentDescription("verre-$index").assertIsDisplayed()
        }
        val elapsedMs = (System.nanoTime() - startedNs) / 1_000_000
        val runtime = Runtime.getRuntime()
        val usedHeapKb = (runtime.totalMemory() - runtime.freeMemory()) / 1024
        Log.i(
            "EnginePremium",
            "matrix compositionMs=$elapsedMs usedHeapKb=$usedHeapKb emulatorOnly=true",
        )
        println("EnginePremium matrix compositionMs=$elapsedMs usedHeapKb=$usedHeapKb")
        assertTrue(elapsedMs >= 0)
    }

    @Test
    fun advancedFocusReachableByDpadAndVisibleWithoutAnimation() {
        compose.setContent {
            EngineTheme(
                tokens = DesignTokens(themeMode = ThemeMode.DARK),
                renderProfile = EngineRenderProfileTokens(
                    profile = EngineRenderProfile.REDUCED,
                    focus = EngineAdvancedFocusTokens(animationDurationMs = 0),
                ),
            ) {
                var focused by remember { mutableStateOf(false) }
                Column {
                    EngineButton(label = "Premier", onClick = {}, focusTokens = io.nuvia.design.core.EngineFocusTokens(requestInitialFocus = true, animationDurationMs = 0))
                    EngineFocusFrame(focused = focused) {
                        EngineButton(
                            label = "Cible premium",
                            onClick = {},
                            modifier = Modifier.onFocusChanged { focused = it.isFocused },
                        )
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Premier").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cible premium").assertIsFocused()
    }

    @Test
    fun reducedMotionTransitionShowsContentImmediately() {
        compose.setContent {
            EngineTheme(
                tokens = DesignTokens(themeMode = ThemeMode.LIGHT),
                renderProfile = EngineRenderProfileTokens(
                    profile = EngineRenderProfile.REDUCED,
                    reduceMotion = true,
                ),
            ) {
                EngineAnimatedVisibility(
                    visible = true,
                    tokens = EngineTransitionTokens().resolve(reduceMotion = true),
                ) {
                    Text("Contenu transition")
                }
            }
        }
        compose.onNodeWithText("Contenu transition").assertIsDisplayed()
    }
}
