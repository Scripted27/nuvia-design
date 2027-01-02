package io.nuvia.design.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.ColorPaletteTokens
import io.nuvia.design.core.FontFamilyCatalog
import io.nuvia.design.core.MenuBackdropMode
import io.nuvia.design.core.MenuPlacement
import io.nuvia.design.core.MenuPresentationTokens
import io.nuvia.design.core.TabBarPlacement
import io.nuvia.design.core.TabPresentationTokens
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.TypographyCustomizationTokens

/**
 * Interactive editor for the engine's theme, typography, tab and menu contracts.
 * State remains owned by the host app: callbacks let the app persist named themes
 * without introducing app/profile storage into engine-core or engine-ui.
 */
@Composable
fun EngineCustomizationPanel(
    appearance: ThemeAppearanceTokens,
    onAppearanceChange: (ThemeAppearanceTokens) -> Unit,
    palette: ColorPaletteTokens,
    onPaletteChange: (ColorPaletteTokens) -> Unit,
    typography: TypographyCustomizationTokens,
    onTypographyChange: (TypographyCustomizationTokens) -> Unit,
    tabs: TabPresentationTokens,
    onTabsChange: (TabPresentationTokens) -> Unit,
    menu: MenuPresentationTokens,
    onMenuChange: (MenuPresentationTokens) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedColorRole by remember { mutableStateOf("background") }
    var colorInput by remember(palette, selectedColorRole) {
        mutableStateOf(palette.colorFor(selectedColorRole).toHexArgb())
    }
    val fontOptions = FontFamilyCatalog.options
    val selectedFontIndex = fontOptions.indexOfFirst { it.id == typography.fontFamilyId }.coerceAtLeast(0)

    // The panel is taller than a TV viewport: it scrolls when its height is
    // bounded, and D-pad focus brings each control into view. Inside a host
    // that already scrolls (unbounded height), it must not scroll itself:
    // a nested verticalScroll receives infinite constraints and crashes.
    BoxWithConstraints(modifier) {
    Column(
        if (maxHeight.value.isFinite()) {
            Modifier.verticalScroll(rememberScrollState())
        } else {
            Modifier
        },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("APPARENCE — curseurs continus")
        SliderRow("Flou", appearance.blurRadiusDp, 0f..100f) {
            onAppearanceChange(appearance.copy(blurRadiusDp = it))
        }
        SliderRow("Matérialité / opacité", appearance.materialOpacity, 0f..1f) {
            onAppearanceChange(appearance.copy(materialOpacity = it))
        }
        SliderRow("Luminosité", appearance.brightness, -1f..1f) {
            onAppearanceChange(appearance.copy(brightness = it))
        }
        SliderRow("Contraste", appearance.contrast, 0f..2f) {
            onAppearanceChange(appearance.copy(contrast = it))
        }
        SliderRow("Intensité couleur", appearance.colorIntensity, 0f..2f) {
            onAppearanceChange(appearance.copy(colorIntensity = it))
        }
        SliderRow("Balance clair / sombre", appearance.lightDarkBalance, 0f..1f) {
            onAppearanceChange(appearance.copy(lightDarkBalance = it))
        }

        Text("COULEURS LIBRES — ARGB")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("background", "surface", "elevatedSurface").forEach { role ->
                Button(onClick = { selectedColorRole = role }) { Text(role.take(8)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("primary", "onPrimary", "text").forEach { role ->
                Button(onClick = { selectedColorRole = role }) { Text(role) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("secondaryText", "outline", "focus").forEach { role ->
                Button(onClick = { selectedColorRole = role }) { Text(role.take(8)) }
            }
        }
        Text("Couleur $selectedColorRole")
        TextField(
            value = colorInput,
            onValueChange = { input ->
                colorInput = input
                input.parseArgbOrNull()?.let { onPaletteChange(palette.withColor(selectedColorRole, it)) }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("#AARRGGBB") },
        )

        Text("TYPOGRAPHIE")
        Button(onClick = {
            val next = fontOptions[(selectedFontIndex + 1) % fontOptions.size]
            onTypographyChange(typography.copy(fontFamilyId = next.id))
        }) {
            Text("Police : ${fontOptions[selectedFontIndex].label}  → suivante")
        }
        SliderRow("Graisse", typography.fontWeight.toFloat(), 100f..900f) {
            val weight = ((it / 100f).toInt() * 100).coerceIn(100, 900)
            onTypographyChange(typography.copy(fontWeight = weight))
        }
        SliderRow("Taille", typography.fontSizeSp, 8f..96f) {
            onTypographyChange(typography.copy(fontSizeSp = it))
        }
        Text("Couleur typographique #${typography.textColorArgb.toHexArgb().removePrefix("#")}")
        TextField(
            value = typography.textColorArgb.toHexArgb(),
            onValueChange = { it.parseArgbOrNull()?.let { argb ->
                onTypographyChange(typography.copy(textColorArgb = argb))
            } },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Couleur texte #AARRGGBB") },
        )

        Text("ONGLETS")
        Button(onClick = {
            val next = TabBarPlacement.entries[(TabBarPlacement.entries.indexOf(tabs.placement) + 1) % TabBarPlacement.entries.size]
            onTabsChange(tabs.copy(placement = next))
        }) { Text("Position : ${tabs.placement}  → suivante") }
        SliderRow("Opacité onglets", tabs.backgroundOpacity, 0f..1f) {
            onTabsChange(tabs.copy(backgroundOpacity = it))
        }
        TextField(
            value = tabs.backgroundArgb.toHexArgb(),
            onValueChange = { it.parseArgbOrNull()?.let { argb -> onTabsChange(tabs.copy(backgroundArgb = argb)) } },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Fond onglets #AARRGGBB") },
        )

        Text("MENUS")
        Button(onClick = {
            val next = if (menu.placement == MenuPlacement.FIXED) MenuPlacement.FLOATING else MenuPlacement.FIXED
            onMenuChange(menu.copy(placement = next))
        }) { Text("Placement menu : ${menu.placement}") }
        Button(onClick = {
            val next = MenuBackdropMode.entries[(MenuBackdropMode.entries.indexOf(menu.backdropMode) + 1) % MenuBackdropMode.entries.size]
            onMenuChange(menu.copy(backdropMode = next))
        }) { Text("Matériau menu : ${menu.backdropMode}") }
        SliderRow("Opacité menu", menu.surfaceOpacity, 0f..1f) {
            onMenuChange(menu.copy(surfaceOpacity = it))
        }
        SliderRow("Rayon flou menu", menu.blurRadiusDp, 0f..100f) {
            onMenuChange(menu.copy(blurRadiusDp = it))
        }
        TextField(
            value = menu.surfaceArgb.toHexArgb(),
            onValueChange = { it.parseArgbOrNull()?.let { argb -> onMenuChange(menu.copy(surfaceArgb = argb)) } },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Surface menu #AARRGGBB") },
        )
    }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$label : ${"%.2f".format(java.util.Locale.ROOT, value)}")
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

private fun ColorPaletteTokens.colorFor(role: String): Long = when (role) {
    "background" -> background
    "surface" -> surface
    "elevatedSurface" -> elevatedSurface
    "primary" -> primary
    "onPrimary" -> onPrimary
    "text" -> text
    "secondaryText" -> secondaryText
    "outline" -> outline
    "focus" -> focus
    else -> error("Unknown semantic color role: $role")
}

private fun ColorPaletteTokens.withColor(role: String, argb: Long): ColorPaletteTokens = when (role) {
    "background" -> copy(background = argb)
    "surface" -> copy(surface = argb)
    "elevatedSurface" -> copy(elevatedSurface = argb)
    "primary" -> copy(primary = argb)
    "onPrimary" -> copy(onPrimary = argb)
    "text" -> copy(text = argb)
    "secondaryText" -> copy(secondaryText = argb)
    "outline" -> copy(outline = argb)
    "focus" -> copy(focus = argb)
    else -> error("Unknown semantic color role: $role")
}

private fun Long.toHexArgb(): String = "#" + toString(16).uppercase().padStart(8, '0')

private fun String.parseArgbOrNull(): Long? {
    val digits = removePrefix("#")
    if (digits.length != 6 && digits.length != 8) return null
    if (digits.any { it.digitToIntOrNull(16) == null }) return null
    val value = digits.toLongOrNull(16) ?: return null
    return if (digits.length == 6) (0xFF000000L or value) else value
}
