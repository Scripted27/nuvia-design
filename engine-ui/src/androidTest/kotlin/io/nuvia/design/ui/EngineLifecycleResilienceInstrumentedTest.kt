package io.nuvia.design.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineBackdropKind
import io.nuvia.design.core.EngineBackdropTokens
import io.nuvia.design.core.EngineFocusTokens
import io.nuvia.design.core.EngineMaterialKind
import io.nuvia.design.core.EngineMaterialTokens
import io.nuvia.design.core.EngineMediaState
import io.nuvia.design.core.EngineMediaTokens
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.EngineTransitionTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Render-lifecycle resilience (NUV-PIS-008) on the CI Android TV emulator.
 * Proves disposal/recomposition behaviour and degraded-mode legibility;
 * no frame/jank/hardware claim, no invented threshold.
 */
class EngineLifecycleResilienceInstrumentedTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun mediaHostSlotDisposedOnUnavailableAndRecreatedOnReturn() {
        var state by mutableStateOf(EngineMediaState.PRESENTING)
        var created = 0
        var disposed = 0
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                EngineMediaFrame(
                    state = state,
                    contentDescription = "Cadre cycle de vie",
                    modifier = Modifier.width(640.dp),
                    requestInitialFocus = true,
                    tokens = EngineMediaTokens(animationDurationMs = 0),
                    onActivate = {},
                ) {
                    DisposableEffect(Unit) {
                        created++
                        onDispose { disposed++ }
                    }
                    Box(Modifier.fillMaxSize().semantics {
                        contentDescription = "surface-hote"
                    })
                }
            }
        }
        compose.onNodeWithContentDescription("Cadre cycle de vie").assertIsFocused()
        compose.onNodeWithContentDescription("surface-hote").assertIsDisplayed()
        assertEquals(1, created); assertEquals(0, disposed)

        // Loading/buffering/paused keep the host slot alive.
        for (kept in listOf(
            EngineMediaState.LOADING,
            EngineMediaState.BUFFERING,
            EngineMediaState.PAUSED,
            EngineMediaState.PRESENTING,
        )) {
            compose.runOnIdle { state = kept }
            compose.waitForIdle()
            compose.onNodeWithContentDescription("surface-hote").assertIsDisplayed()
        }
        assertEquals(1, created); assertEquals(0, disposed)

        // Unavailable/error/idle dispose the slot: no residual host content,
        // focus stays on the frame itself.
        for (gone in listOf(
            EngineMediaState.UNAVAILABLE,
            EngineMediaState.ERROR,
            EngineMediaState.IDLE,
        )) {
            compose.runOnIdle { state = EngineMediaState.PRESENTING }
            compose.waitForIdle()
            compose.runOnIdle { state = gone }
            compose.waitForIdle()
            compose.onNodeWithContentDescription("surface-hote").assertDoesNotExist()
            compose.onNodeWithContentDescription("Cadre cycle de vie").assertIsFocused()
        }
        // Initial creation + recreation after ERROR and IDLE (the first
        // UNAVAILABLE follows PRESENTING directly): balanced disposal.
        assertEquals(3, created)
        assertEquals(3, disposed)

        // Full removal disposes nothing twice (slot already gone).
        compose.runOnIdle { state = EngineMediaState.UNAVAILABLE }
        compose.waitForIdle()
        assertEquals(3, disposed)
    }

    @Test
    fun repeatedProfileDensitySizeCyclesKeepContentAndBalanceDisposal() {
        var cycle by mutableStateOf(0)
        var created = 0
        var disposed = 0
        val profiles = EngineRenderProfile.entries
        val sizes = listOf(1280 to 1f, 1920 to 1.5f, 3840 to 2f, 1280 to 2f)
        compose.setContent {
            val (widthPx, density) = sizes[cycle % sizes.size]
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                EngineTheme(
                    tokens = DesignTokens(
                        themeMode = if (cycle % 2 == 0) ThemeMode.DARK else ThemeMode.LIGHT,
                    ),
                    renderProfile = EngineRenderProfileTokens(
                        profile = profiles[cycle % profiles.size],
                        reduceMotion = cycle % 2 == 1,
                    ),
                ) {
                    EngineBackdrop(
                        modifier = Modifier.size((widthPx / density).dp, 240.dp),
                        tokens = EngineBackdropTokens(kind = EngineBackdropKind.HOST_CONTENT),
                        hostContent = {
                            DisposableEffect(cycle) {
                                created++
                                onDispose { disposed++ }
                            }
                            Box(Modifier.fillMaxSize().semantics {
                                contentDescription = "fond-hote"
                            })
                        },
                    ) {
                        EngineMaterialSurface(
                            material = EngineMaterialTokens(kind = EngineMaterialKind.GLASS),
                            // Degraded renderer: no blur, no transparency.
                            capabilities = RenderCapabilities(
                                supportsBlur = false,
                                supportsTransparency = false,
                            ),
                            contentDescription = "surface-degradee",
                        ) {
                            Text("Contenu lisible sans flou ni transparence")
                        }
                    }
                }
            }
        }
        repeat(12) {
            compose.waitForIdle()
            compose.onNodeWithContentDescription("fond-hote").assertIsDisplayed()
            compose.onNodeWithContentDescription("surface-degradee").assertIsDisplayed()
            compose.onNodeWithText("Contenu lisible sans flou ni transparence")
                .assertIsDisplayed()
            compose.runOnIdle { cycle++ }
        }
        compose.waitForIdle()
        // Every host backdrop instance except the live one was disposed:
        // no persistent reference accumulates across cycles.
        assertEquals(created - 1, disposed)
    }

    @Test
    fun initialFocusRequestedWhenComponentBecomesEnabled() {
        var enabled by mutableStateOf(false)
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Column {
                    EngineButton(
                        label = "Cible différée",
                        onClick = {},
                        enabled = enabled,
                        focusTokens = EngineFocusTokens(
                            requestInitialFocus = true,
                            animationDurationMs = 0,
                        ),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle { enabled = true }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cible différée").assertIsFocused()
    }

    @Test
    fun explicitTransitionTokensStillRespectReducedMotion() {
        var visible by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            EngineTheme(
                tokens = DesignTokens(themeMode = ThemeMode.LIGHT),
                renderProfile = EngineRenderProfileTokens(
                    profile = EngineRenderProfile.BALANCED,
                    reduceMotion = true,
                ),
            ) {
                EngineAnimatedVisibility(
                    visible = visible,
                    // Explicit long tokens must not override reduced motion.
                    tokens = EngineTransitionTokens(durationMs = 5_000),
                ) {
                    Text("Transition instantanée")
                }
            }
        }
        compose.runOnIdle { visible = true }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Transition instantanée").assertIsDisplayed()
        compose.mainClock.autoAdvance = true
    }
}
