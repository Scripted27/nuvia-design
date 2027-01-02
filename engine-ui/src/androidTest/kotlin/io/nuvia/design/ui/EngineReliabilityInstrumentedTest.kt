package io.nuvia.design.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.HeroArtwork
import io.nuvia.design.core.HeroItem
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.EngineFocusTokens
import io.nuvia.design.core.ColorPaletteTokens
import io.nuvia.design.core.MenuPresentationTokens
import io.nuvia.design.core.TabPresentationTokens
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.TypographyCustomizationTokens
import io.nuvia.design.core.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Regression tests for the NUV-PIS-015 reliability defects (D1/D5/D6/D7). */
class EngineReliabilityInstrumentedTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tabBarNavigatesIntoSelectedTabWithHostRequester() {
        // D1: with a host selectedTabFocusRequester, moving back into the
        // selected tab targeted the unattached internal requester and the
        // key was consumed without moving.
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                var navigation by remember {
                    mutableStateOf(TabNavigationState(selectedTabId = "b", focusedTabId = "b"))
                }
                val hostRequester = remember { FocusRequester() }
                Box(Modifier.size(960.dp, 200.dp)) {
                    EngineTabBar(
                        tabs = listOf(
                            EngineTab("a", "Alpha"),
                            EngineTab("b", "Beta"),
                            EngineTab("c", "Gamma"),
                        ),
                        navigation = navigation,
                        onNavigationChange = { navigation = it },
                        requestInitialFocus = true,
                        selectedTabFocusRequester = hostRequester,
                    )
                }
            }
        }
        compose.onNodeWithText("Beta").assertIsFocused().assertIsSelected()
        compose.onNodeWithText("Beta").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Beta").performKeyInput { pressKey(Key.DirectionLeft) }
        compose.waitForIdle()
        compose.onNodeWithText("Alpha").assertIsFocused()
        compose.onNodeWithText("Alpha").performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        compose.onNodeWithText("Beta").assertIsFocused().assertIsSelected()
        compose.onNodeWithText("Beta").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Beta").performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        compose.onNodeWithText("Gamma").assertIsFocused()
    }

    @Test
    fun dialogRequesterSwapDoesNotStealFocusAndCloseRestoresLatest() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                var open by remember { mutableStateOf(false) }
                var useSecond by remember { mutableStateOf(false) }
                val first = remember { FocusRequester() }
                val second = remember { FocusRequester() }
                Column(Modifier.size(960.dp, 540.dp)) {
                    Row {
                        EngineButton(
                            label = "Premier", onClick = { open = true },
                            modifier = Modifier.focusRequester(first),
                            focusTokens = EngineFocusTokens(
                                requestInitialFocus = true, animationDurationMs = 0,
                            ),
                        )
                        EngineButton(
                            label = "Second", onClick = {},
                            modifier = Modifier.focusRequester(second),
                            focusTokens = EngineFocusTokens(animationDurationMs = 0),
                        )
                    }
                    EngineButton(
                        label = "Basculer", onClick = { useSecond = true },
                        focusTokens = EngineFocusTokens(animationDurationMs = 0),
                    )
                    if (open) {
                        EngineDialog(
                            title = "Confirmer ?",
                            primaryLabel = "Valider", onPrimary = {},
                            secondaryLabel = "Annuler",
                            onSecondary = { useSecond = true },
                            onDismiss = { open = false },
                            initialFocus = EngineDialogInitialFocus.SECONDARY,
                            focusTokens = EngineFocusTokens(animationDurationMs = 0),
                            restoreFocusRequester = if (useSecond) second else first,
                        )
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Premier").assertIsFocused()
        compose.onNodeWithContentDescription("Premier").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Annuler").assertIsFocused()
        // Swapping the restore requester while open must not move focus
        // behind the dialog.
        compose.onNodeWithContentDescription("Annuler").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Annuler").assertIsFocused()
        androidx.test.espresso.Espresso.pressBack()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Second").assertIsFocused()
    }

    @Test
    fun backdropMenuConfinesFocusAndRestoresOnClose() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                var open by remember { mutableStateOf(false) }
                val opener = remember { FocusRequester() }
                Box(Modifier.size(960.dp, 540.dp)) {
                    EngineButton(
                        label = "Menu", onClick = { open = true },
                        modifier = Modifier.focusRequester(opener),
                        focusTokens = EngineFocusTokens(
                            requestInitialFocus = true, animationDurationMs = 0,
                        ),
                    )
                    EngineBackdropMenuDialog(
                        visible = open,
                        tokens = MenuPresentationTokens(),
                        onDismissRequest = { open = false },
                        paneTitle = "Menu de test",
                        restoreFocusRequester = opener,
                    ) {
                        Column {
                            EngineButton(
                                label = "Action un", onClick = {},
                                focusTokens = EngineFocusTokens(animationDurationMs = 0),
                            )
                            EngineButton(
                                label = "Action deux", onClick = {},
                                focusTokens = EngineFocusTokens(animationDurationMs = 0),
                            )
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Menu").assertIsFocused()
        compose.onNodeWithContentDescription("Menu").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Action un").assertIsFocused()
        compose.onNodeWithContentDescription("Action un").performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Action deux").assertIsFocused()
        compose.onNodeWithContentDescription("Action deux").performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Action deux").assertIsFocused()
        androidx.test.espresso.Espresso.pressBack()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Menu").assertIsFocused()
    }

    @Test
    fun reducedProfileIsResolvedByEngineTheme() {
        // D7: REDUCED used to reach descendants unresolved (reduceMotion
        // false, glass blur, 150 ms focus animation).
        var captured: EngineRenderProfileTokens? = null
        compose.setContent {
            EngineTheme(
                tokens = DesignTokens(themeMode = ThemeMode.DARK),
                renderProfile = EngineRenderProfileTokens(profile = EngineRenderProfile.REDUCED),
            ) {
                captured = EnginePremium.renderProfile()
                Box(Modifier.size(100.dp))
            }
        }
        compose.waitForIdle()
        val profile = captured!!
        assertTrue(profile.reduceMotion)
        assertEquals(0f, profile.material.blurRadiusDp)
        assertEquals(0, profile.focus.animationDurationMs)
    }

    @Test
    fun hostStringsAndButtonTargetSize() {
        compose.setContent {
            EngineTheme(
                tokens = DesignTokens(themeMode = ThemeMode.DARK),
                strings = EngineStrings(loading = "Loading custom"),
            ) {
                Column(Modifier.size(960.dp, 540.dp)) {
                    EngineLoadingState()
                    EngineButton(label = "Cible", onClick = {})
                }
            }
        }
        compose.onNodeWithText("Loading custom").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cible").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun heroGalleryDoesNotRotateUnderReducedMotion() {
        // D6: HeroBannerGallery ignored ReduceMotion and rotated anyway.
        val items = listOf(
            HeroItem("one", HeroArtwork("art-one", "asset://one"), "Premier titre"),
            HeroItem("two", HeroArtwork("art-two", "asset://two"), "Second titre"),
        )
        compose.setContent {
            EngineTheme(
                tokens = DesignTokens(themeMode = ThemeMode.DARK),
                renderProfile = EngineRenderProfileTokens(profile = EngineRenderProfile.REDUCED),
            ) {
                Column(Modifier.size(960.dp, 540.dp)) {
                    HeroBannerGallery(
                        items = items,
                        artwork = emptyMap(),
                        rotationIntervalMillis = 100L,
                        crossfadeMillis = 0,
                    )
                }
            }
        }
        compose.onNodeWithText("Premier titre").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_000L)
        compose.waitForIdle()
        compose.onNodeWithText("Premier titre").assertIsDisplayed()
        compose.onNodeWithText("Second titre").assertDoesNotExist()
    }

    @Test
    fun customizationPanelInsideScrollingHostDoesNotCrash() {
        // Regression: the panel scrolled itself unconditionally; inside a
        // host screen that already scrolls it received infinite height
        // constraints and crashed the settings screen on measure.
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Column(Modifier.size(960.dp, 540.dp).verticalScroll(rememberScrollState())) {
                    EngineCustomizationPanel(
                        appearance = ThemeAppearanceTokens(), onAppearanceChange = {},
                        palette = ColorPaletteTokens(
                            background = 0xFF000000, surface = 0xFF111111,
                            elevatedSurface = 0xFF222222, primary = 0xFF3366FF,
                            onPrimary = 0xFFFFFFFF, text = 0xFFFFFFFF,
                            secondaryText = 0xFFCCCCCC, outline = 0xFF888888,
                            focus = 0xFFFFCC00,
                        ),
                        onPaletteChange = {},
                        typography = TypographyCustomizationTokens(), onTypographyChange = {},
                        tabs = TabPresentationTokens(), onTabsChange = {},
                        menu = MenuPresentationTokens(), onMenuChange = {},
                    )
                }
            }
        }
        compose.onNodeWithText("APPARENCE — curseurs continus").assertIsDisplayed()
    }
}
