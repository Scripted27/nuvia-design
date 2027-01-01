package io.nuvia.design.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.espresso.Espresso
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineFocusTokens
import io.nuvia.design.core.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Instrumented D-pad focus validation on the real components (NUV-PIS-003).
 * Runs on the Android TV emulator in CI; it does not claim MiBox hardware
 * validation, which remains a separate measured protocol.
 */
class EngineFocusInstrumentedTest {

    @get:Rule
    val compose = createComposeRule()

    private val initial = EngineFocusTokens(requestInitialFocus = true, animationDurationMs = 0)

    private fun key(description: String, key: Key) {
        compose.onNodeWithContentDescription(description).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun initialFocusIsDeterministicAndFourDirectionsMoveInGrid() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Box(Modifier.size(960.dp, 540.dp)) {
                    EngineGrid(columns = 3, modifier = Modifier.fillMaxSize()) {
                        items((1..7).toList()) { index ->
                            EngineCard(
                                title = "Carte $index",
                                onClick = {},
                                width = 180.dp,
                                artworkHeight = 60.dp,
                                focusTokens = if (index == 1) initial else EngineFocusTokens(animationDurationMs = 0),
                            )
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Carte 1").assertIsFocused()
        key("Carte 1", Key.DirectionRight)
        compose.onNodeWithContentDescription("Carte 2").assertIsFocused()
        key("Carte 2", Key.DirectionDown)
        compose.onNodeWithContentDescription("Carte 5").assertIsFocused()
        key("Carte 5", Key.DirectionLeft)
        compose.onNodeWithContentDescription("Carte 4").assertIsFocused()
        key("Carte 4", Key.DirectionUp)
        compose.onNodeWithContentDescription("Carte 1").assertIsFocused()
        // Incomplete last row: down from Carte 6 reaches Carte 7, then stays in grid.
        key("Carte 1", Key.DirectionRight); key("Carte 2", Key.DirectionRight)
        key("Carte 3", Key.DirectionDown)
        compose.onNodeWithContentDescription("Carte 6").assertIsFocused()
        key("Carte 6", Key.DirectionDown)
        compose.onNodeWithContentDescription("Carte 7").assertIsFocused()
    }

    @Test
    fun focusMovesBetweenRowsAndRowAutoScrolls() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Column(Modifier.size(700.dp, 420.dp)) {
                    EngineRow(title = "Rangée A") {
                        items((1..10).toList()) { index ->
                            EngineCard(
                                title = "A$index", onClick = {}, width = 180.dp, artworkHeight = 50.dp,
                                focusTokens = if (index == 1) initial else EngineFocusTokens(animationDurationMs = 0),
                            )
                        }
                    }
                    EngineRow(title = "Rangée B") {
                        items(listOf("B1", "B2")) { name ->
                            EngineCard(title = name, onClick = {}, width = 180.dp, artworkHeight = 50.dp)
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("A1").assertIsFocused()
        repeat(9) { index -> key("A${index + 1}", Key.DirectionRight) }
        // Auto-scroll brought the last card into composition and focus.
        compose.onNodeWithContentDescription("A10").assertIsFocused().assertIsDisplayed()
        repeat(9) { index -> key("A${10 - index}", Key.DirectionLeft) }
        compose.onNodeWithContentDescription("A1").assertIsFocused()
        key("A1", Key.DirectionDown)
        compose.onNodeWithContentDescription("B1").assertIsFocused()
        key("B1", Key.DirectionUp)
        compose.onNodeWithContentDescription("A1").assertIsFocused()
    }

    @Test
    fun disabledIsNotFocusableAndActivationIsUniquePerPress() {
        var activations = 0
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                Column {
                    EngineButton("Départ", onClick = {}, focusTokens = initial)
                    EngineButton("Désactivé", onClick = { activations += 100 }, enabled = false)
                    EngineButton("Cible", onClick = { activations += 1 })
                }
            }
        }
        compose.onNodeWithContentDescription("Départ").assertIsFocused()
        key("Départ", Key.DirectionDown)
        // Disabled: no RequestFocus action is exposed at all.
        compose.onNodeWithContentDescription("Désactivé").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Cible").assertIsFocused()
        key("Cible", Key.DirectionCenter)
        assertEquals(1, activations)
        repeat(3) { key("Cible", Key.DirectionCenter) }
        assertEquals(4, activations)
    }

    @Test
    fun dynamicDataRemovalKeepsAFocusedItem() {
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                var names by remember { mutableStateOf(listOf("Un", "Deux", "Trois")) }
                Column {
                    EngineRow {
                        items(names, key = { it }) { name ->
                            EngineCard(
                                title = name, onClick = {}, width = 160.dp, artworkHeight = 40.dp,
                                focusTokens = if (name == "Un") initial else EngineFocusTokens(animationDurationMs = 0),
                            )
                        }
                    }
                    EngineButton("Retirer", onClick = { names = listOf("Deux", "Trois") })
                }
            }
        }
        compose.onNodeWithContentDescription("Un").assertIsFocused()
        key("Un", Key.DirectionDown)
        compose.onNodeWithContentDescription("Retirer").assertIsFocused()
        key("Retirer", Key.DirectionCenter)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Deux").assertIsDisplayed()
        // Focus was on the button, which survives the data change.
        compose.onNodeWithContentDescription("Retirer").assertIsFocused()
    }

    @Test
    fun sliderSwitchAndSelectionRespondToDpad() {
        var slider = 0.5f
        var checked = false
        var selected = "Sombre"
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                var sliderState by remember { mutableStateOf(0.5f) }
                var checkedState by remember { mutableStateOf(false) }
                var selectedState by remember { mutableStateOf("Sombre") }
                Column(Modifier.width(700.dp)) {
                    EngineSliderSetting(
                        label = "Flou", value = sliderState,
                        onValueChange = { sliderState = it; slider = it },
                        valueRange = 0f..1f,
                    )
                    EngineSwitchSetting(
                        label = "Animations", checked = checkedState,
                        onCheckedChange = { checkedState = it; checked = it },
                    )
                    EngineSelectionSetting(
                        label = "Thème", options = listOf("Sombre", "Clair"),
                        selected = selectedState, optionLabel = { it },
                        onSelect = { selectedState = it; selected = it },
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Flou")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Flou").assertIsFocused()
        compose.onNodeWithContentDescription("Flou").performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        assertTrue("slider value should increase, was $slider", slider > 0.5f)
        key("Flou", Key.DirectionDown)
        compose.onNodeWithContentDescription("Animations").assertIsFocused()
        key("Animations", Key.DirectionCenter)
        assertTrue(checked)
        key("Animations", Key.DirectionDown)
        // Down lands on the nearest option; Left normalises to the first.
        compose.onNodeWithContentDescription("Clair").performKeyInput { pressKey(Key.DirectionLeft) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Sombre").assertIsFocused()
        key("Sombre", Key.DirectionRight)
        compose.onNodeWithContentDescription("Clair").assertIsFocused()
        key("Clair", Key.DirectionCenter)
        assertEquals("Clair", selected)
    }

    @Test
    fun dialogConfinesFocusBackDismissesAndRestoresFocus() {
        var dismissed = 0
        compose.setContent {
            EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
                var open by remember { mutableStateOf(false) }
                val opener = remember { FocusRequester() }
                Box(Modifier.size(960.dp, 540.dp)) {
                    EngineButton(
                        label = "Ouvrir", onClick = { open = true },
                        modifier = Modifier.focusRequester(opener), focusTokens = initial,
                    )
                    if (open) {
                        EngineDialog(
                            title = "Confirmer ?",
                            primaryLabel = "Valider", onPrimary = {},
                            secondaryLabel = "Annuler", onSecondary = { open = false },
                            onDismiss = { dismissed += 1; open = false },
                            initialFocus = EngineDialogInitialFocus.SECONDARY,
                            focusTokens = EngineFocusTokens(animationDurationMs = 0),
                            restoreFocusRequester = opener,
                        ) { Text("Contenu générique du dialogue.") }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Ouvrir").assertIsFocused()
        key("Ouvrir", Key.DirectionCenter)
        compose.onNodeWithText("Confirmer ?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Annuler").assertIsFocused()
        key("Annuler", Key.DirectionRight)
        compose.onNodeWithContentDescription("Valider").assertIsFocused()
        // Confinement: Right at the edge must not reach the opener behind.
        key("Valider", Key.DirectionRight)
        compose.onNodeWithContentDescription("Valider").assertIsFocused()
        Espresso.pressBack()
        compose.waitForIdle()
        assertEquals(1, dismissed)
        compose.onNodeWithContentDescription("Ouvrir").assertIsFocused()
    }

    @Test
    fun graphicMatrixResolutionsThemesLongTextReducedMotion() {
        // 720p / 1080p / 4K logical sizes with TV densities, light and dark,
        // long labels, reduced motion (0 ms). Observed: composition and
        // display only; no frame-time claim is made from an emulator.
        val cases = listOf(
            Triple(1280, 720, ThemeMode.DARK),
            Triple(1920, 1080, ThemeMode.LIGHT),
            Triple(3840, 2160, ThemeMode.DARK),
        )
        var caseIndex by mutableStateOf(0)
        compose.setContent {
            val (widthPx, heightPx, mode) = cases[caseIndex]
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                EngineTheme(tokens = DesignTokens(themeMode = mode)) {
                    Box(
                        Modifier
                            .size((widthPx / 2).dp, (heightPx / 2).dp)
                            .background(Color.Black),
                    ) {
                        Column {
                            EngineCard(
                                title = "Un titre volontairement très long qui doit être tronqué proprement sans casser la mise en page TV",
                                subtitle = "Sous-titre également long pour vérifier le contraste et la troncature",
                                badge = "4K", onClick = {},
                                focusTokens = initial,
                            )
                            EngineButton(
                                label = "Action au libellé long",
                                onClick = {},
                                focusTokens = EngineFocusTokens(animationDurationMs = 0),
                            )
                        }
                    }
                }
            }
        }
        repeat(cases.size) { index ->
            compose.runOnIdle { caseIndex = index }
            compose.waitForIdle()
            compose.onNodeWithText("Action au libellé long").assertIsDisplayed()
            compose.onNodeWithContentDescription(
                "Un titre volontairement très long qui doit être tronqué proprement sans casser la mise en page TV, " +
                    "Sous-titre également long pour vérifier le contraste et la troncature, 4K",
            ).assertIsDisplayed()
        }
    }
}
