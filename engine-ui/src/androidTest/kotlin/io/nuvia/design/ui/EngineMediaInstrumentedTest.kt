package io.nuvia.design.ui

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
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
import io.nuvia.design.core.EngineMediaState
import io.nuvia.design.core.EngineMediaSurfaceKind
import io.nuvia.design.core.EngineMediaTokens
import io.nuvia.design.core.HeroAction
import io.nuvia.design.core.HeroArtwork
import io.nuvia.design.core.HeroContentState
import io.nuvia.design.core.HeroItem
import io.nuvia.design.core.HeroMetadata
import io.nuvia.design.core.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Instrumented media-frame validation (NUV-PIS-004) on the Android TV
 * emulator in CI. It proves focus/state presentation around host slots;
 * it does not claim MiBox hardware or protected-surface validation.
 */
class EngineMediaInstrumentedTest {

    @get:Rule
    val compose = createComposeRule()

    private fun heroItem() = HeroItem(
        id = "hero-1",
        artwork = HeroArtwork(id = "art-1", uri = "host://artwork"),
        title = "Titre très long de démonstration pour vérifier la troncature",
        metadata = HeroMetadata(subtitle = "Sous-titre", badges = listOf("HD")),
        actions = listOf(HeroAction(id = "play", label = "Lire")),
    )

    @Test
    fun mediaFrameFocusActivationOnceAndStateAppearanceDisappearance() {
        var activations = 0
        var state by mutableStateOf(EngineMediaState.LOADING)
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Column(Modifier.size(960.dp, 540.dp)) {
                    EngineMediaFrame(
                        state = state,
                        contentDescription = "Cadre média",
                        modifier = Modifier.width(640.dp),
                        requestInitialFocus = true,
                        tokens = EngineMediaTokens(animationDurationMs = 0),
                        onActivate = { activations++ },
                    ) {
                        Box(Modifier.fillMaxSize().background(Color.DarkGray))
                    }
                    EngineButton(label = "Basculer", onClick = {
                        state = if (state == EngineMediaState.LOADING) {
                            EngineMediaState.PRESENTING
                        } else {
                            EngineMediaState.ERROR
                        }
                    })
                }
            }
        }
        compose.onNodeWithContentDescription("Cadre média").assertIsFocused()
        compose.onNodeWithContentDescription("Chargement du média").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cadre média").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        compose.waitForIdle()
        assertEquals(1, activations)
        // State appearance/disappearance driven by the host.
        compose.runOnIdle { state = EngineMediaState.PRESENTING }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Chargement du média").assertDoesNotExist()
        compose.runOnIdle { state = EngineMediaState.ERROR }
        compose.waitForIdle()
        compose.onNodeWithText("Média momentanément indisponible").assertIsDisplayed()
        compose.runOnIdle { state = EngineMediaState.PAUSED }
        compose.waitForIdle()
        compose.onNodeWithText("Pause").assertIsDisplayed()
    }

    @Test
    fun androidViewSurfaceSlotIsHostedAndFocusable() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Box(Modifier.size(960.dp, 540.dp)) {
                    EngineMediaFrame(
                        state = EngineMediaState.PRESENTING,
                        contentDescription = "Surface hôte",
                        factory = { context -> SurfaceView(context) },
                        surfaceKind = EngineMediaSurfaceKind.SURFACE_VIEW,
                        modifier = Modifier.width(640.dp),
                        requestInitialFocus = true,
                        tokens = EngineMediaTokens(reduceMotion = true),
                        onActivate = {},
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Surface hôte").assertIsFocused()
    }

    @Test
    fun heroStateAndGalleryNewNamesComposeAcrossResolutionsAndThemes() {
        // 720p / 1080p / 4K logical sizes, dark then light, long text.
        val sizes = listOf(1280.dp to 720.dp, 1920.dp to 1080.dp, 3840.dp to 2160.dp)
        var index by mutableStateOf(0)
        var dark by mutableStateOf(true)
        compose.setContent {
            val (width, height) = sizes[index]
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                EngineTheme(
                    tokens = DesignTokens(
                        themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                    ),
                ) {
                    Box(Modifier.size(width, height)) {
                        HeroBannerState(
                            state = HeroContentState.Ready(listOf(heroItem())),
                            modifier = Modifier.fillMaxSize(),
                            artworkContent = { _, modifier ->
                                Box(modifier.background(Color(0xFF142238)))
                            },
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Lire").assertIsDisplayed()
        compose.runOnIdle { index = 1 }
        compose.waitForIdle()
        compose.onNodeWithText("Lire").assertIsDisplayed()
        compose.runOnIdle { index = 2; dark = false }
        compose.waitForIdle()
        compose.onNodeWithText("Lire").assertIsDisplayed()
    }

    @Test
    @Suppress("DEPRECATION")
    fun deprecatedHeroFacadesStillCompileAndRender() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Box(Modifier.size(960.dp, 540.dp)) {
                    HeroBanner(
                        state = HeroContentState.Empty,
                        modifier = Modifier.fillMaxSize(),
                        artworkContent = { _, modifier -> Box(modifier) },
                    )
                }
            }
        }
        compose.onNodeWithText("Aucun contenu à la une").assertIsDisplayed()
    }

    @Test
    fun heroGalleryAdaptiveHeightRendersActions() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Box(Modifier.size(960.dp, 540.dp)) {
                    HeroBannerGallery(
                        items = listOf(heroItem()),
                        artwork = emptyMap(),
                        modifier = Modifier.width(900.dp),
                    )
                }
            }
        }
        compose.onNodeWithText("Lire").assertIsDisplayed()
    }
}
