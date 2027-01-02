package io.nuvia.design.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.ui.EngineButton
import io.nuvia.design.ui.EngineDialog
import io.nuvia.design.ui.EngineDialogInitialFocus
import io.nuvia.design.ui.EngineCard
import io.nuvia.design.ui.EngineEmptyState
import io.nuvia.design.ui.EngineRow
import io.nuvia.design.ui.EngineSelectionSetting
import io.nuvia.design.ui.EngineSliderSetting
import io.nuvia.design.ui.EngineSwitchSetting
import io.nuvia.design.ui.EngineTheme
import io.nuvia.design.ui.EngineThemePreview

/** Previews for the TV component foundation; sample data only, no client logic. */
@Preview(widthDp = 960, heightDp = 540)
@Composable
fun TvComponentsPreview() {
    EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF101418))
                .padding(vertical = 24.dp),
        ) {
            EngineRow(title = "Exemple") {
                items(listOf("Alpha", "Beta", "Gamma")) { name ->
                    EngineCard(
                        title = name,
                        subtitle = "Sous-titre",
                        badge = "HD",
                        onClick = {},
                    ) {
                        Box(Modifier.fillMaxSize().background(Color(0xFF335577)))
                    }
                }
            }
            EngineButton(label = "Action", onClick = {}, modifier = Modifier.padding(24.dp))
            EngineEmptyState(title = "Aucun élément", message = "État vide d'exemple")
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
fun TvSettingsPreview() {
    EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF101418))
                .padding(vertical = 24.dp),
        ) {
            EngineSliderSetting(
                label = "Flou",
                value = 24f,
                onValueChange = {},
                valueRange = 0f..100f,
                valueLabel = "24 dp",
            )
            EngineSwitchSetting(label = "Animations", checked = true, onCheckedChange = {})
            EngineSelectionSetting(
                label = "Thème",
                options = listOf("Sombre", "Clair"),
                selected = "Sombre",
                optionLabel = { it },
                onSelect = {},
            )
            EngineThemePreview(
                appearance = ThemeAppearanceTokens(blurRadiusDp = 24f, materialOpacity = 0.85f),
                modifier = Modifier.padding(24.dp),
            )
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
fun TvDialogPreview() {
    EngineTheme(tokens = DesignTokens(themeMode = ThemeMode.DARK)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF101418))) {
            EngineDialog(
                title = "Confirmer l'action ?",
                primaryLabel = "Valider",
                onPrimary = {},
                secondaryLabel = "Annuler",
                onSecondary = {},
                onDismiss = {},
                initialFocus = EngineDialogInitialFocus.SECONDARY,
            )
        }
    }
}
