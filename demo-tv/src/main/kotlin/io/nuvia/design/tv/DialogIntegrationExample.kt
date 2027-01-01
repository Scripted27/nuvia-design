package io.nuvia.design.tv

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineFocusTokens
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.ui.EngineButton
import io.nuvia.design.ui.EngineDialog
import io.nuvia.design.ui.EngineDialogInitialFocus
import io.nuvia.design.ui.EngineSliderSetting
import io.nuvia.design.ui.EngineSwitchSetting
import io.nuvia.design.ui.EngineTheme

/**
 * Minimal compilable integration example for the TV interface owner
 * (NUV-PIS-003): settings controls plus a generic dialog whose focus is
 * confined, starts on the secondary action, and returns to the opener.
 * Sample state only; no client domain logic.
 */
@Composable
fun DialogIntegrationExample() {
    EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
        var blur by remember { mutableStateOf(24f) }
        var animations by remember { mutableStateOf(true) }
        var dialogOpen by remember { mutableStateOf(false) }
        val openerFocus = remember { FocusRequester() }
        Column {
            EngineSliderSetting(
                label = "Flou",
                value = blur,
                onValueChange = { blur = it },
                valueRange = 0f..100f,
                valueLabel = "${blur.toInt()} dp",
            )
            EngineSwitchSetting(
                label = "Animations",
                checked = animations,
                onCheckedChange = { animations = it },
            )
            EngineButton(
                label = "Ouvrir le dialogue",
                onClick = { dialogOpen = true },
                modifier = Modifier.focusRequester(openerFocus),
                focusTokens = EngineFocusTokens(requestInitialFocus = true),
            )
        }
        if (dialogOpen) {
            EngineDialog(
                title = "Confirmer ?",
                primaryLabel = "Valider",
                onPrimary = { dialogOpen = false },
                secondaryLabel = "Annuler",
                onSecondary = { dialogOpen = false },
                onDismiss = { dialogOpen = false },
                initialFocus = EngineDialogInitialFocus.SECONDARY,
                restoreFocusRequester = openerFocus,
            ) {
                Text("Le moteur affiche, le client décide.")
            }
        }
    }
}
