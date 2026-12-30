package io.nuvia.design.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EngineDemoApp() }
    }
}

private val Ink = Color(0xFF080D18)
private val Panel = Color(0xFF121D30)
private val Raised = Color(0xFF1A2940)
private val Accent = Color(0xFF78D7C2)
private val Muted = Color(0xFF9BAAC0)

@Composable
private fun EngineDemoApp() {
    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Accent,
        onBackground = Color(0xFFF3F7FC), onSurface = Color(0xFFF3F7FC)
    )) {
        var iconSize by remember { mutableFloatStateOf(40f) }
        var corner by remember { mutableFloatStateOf(26f) }
        var selected by remember { mutableIntStateOf(0) }
        var focused by remember { mutableIntStateOf(0) }
        var theme by remember { mutableStateOf(ThemeMode.DARK) }
        val tabs = remember { listOf("Accueil", "Bibliothèque", "Découvrir", "Réglages") }
        val tokens = remember(iconSize, corner, theme) {
            DesignTokens(
                icons = IconTokens(iconSize, IconShape.ROUNDED),
                menus = MenuTokens(620f, 640f, corner),
                themeMode = theme
            )
        }
        val backgroundBrush = remember {
            Brush.linearGradient(listOf(Ink, Color(0xFF101D32), Color(0xFF17283C)))
        }
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(backgroundBrush)
                .padding(horizontal = 42.dp, vertical = 30.dp)
        ) {
            val availableWidth = maxWidth
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("NUVIA", color = Color.White, fontWeight = FontWeight.Black,
                            style = MaterialTheme.typography.headlineMedium)
                        Text("DESIGN ENGINE  /  RENDU COMPOSE", color = Accent,
                            style = MaterialTheme.typography.labelMedium)
                    }
                    Surface(color = Color(0xFF20384A), shape = CircleShape) {
                        Text("DÉMO AUTONOME  •  0.1.0",
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            color = Accent, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(26.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    tabs.forEachIndexed { index, label ->
                        val active = selected == index
                        Box(
                            Modifier.clip(RoundedCornerShape(18.dp))
                                .background(if (active) Accent.copy(alpha = 0.18f) else Color.Transparent)
                                .border(if (focused == index) 2.dp else 1.dp,
                                    if (focused == index) Accent else Color(0xFF34445A), RoundedCornerShape(18.dp))
                                .onFocusChanged { state ->
                                    if (state.isFocused) {
                                        focused = index
                                        val next = reduceTabNavigation(
                                            TabNavigationState(selectedTabId = selected.toString()),
                                            TabNavigationEvent.Focus(index.toString()), TabFocusPolicy.FOCUS_SELECT
                                        )
                                        selected = next.selectedTabId?.toIntOrNull() ?: selected
                                    }
                                }
                                .onKeyEvent { event ->
                                    if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                                        selected = index; true
                                    } else false
                                }
                                .focusable().padding(horizontal = 22.dp, vertical = 13.dp)
                        ) {
                            Text(label, color = if (active) Accent else Color.White,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1.15f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Un moteur. Des interfaces cohérentes.", color = Color.White,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Les mêmes contrats pilotent les composants, les dimensions et le comportement de focus.",
                            color = Muted, style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FeatureCard("TOKENS", "Icônes ${iconSize.toInt()} dp", "Forme arrondie", Modifier.weight(1f))
                            FeatureCard("FOCUS TV", "Sélection au focus", "Sans appuyer sur OK", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FeatureCard("EFFETS", "Repli explicite", "Surface lisible", Modifier.weight(1f))
                            FeatureCard("PRÉCHARGEMENT", "Budget borné", "Voisins adjacents", Modifier.weight(1f))
                        }
                    }
                    Surface(Modifier.width((availableWidth * 0.39f).coerceAtMost(tokens.menus.widthDp.dp)).fillMaxHeight(),
                        color = Panel.copy(alpha = 0.96f), shape = RoundedCornerShape(tokens.menus.cornerRadiusDp.dp),
                        tonalElevation = 8.dp) {
                        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("PERSONNALISATION", color = Accent, style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold)
                            Text("Taille des icônes", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Slider(value = iconSize, onValueChange = { iconSize = it }, valueRange = 28f..64f)
                            Text("${iconSize.toInt()} dp", color = Muted)
                            Spacer(Modifier.height(4.dp))
                            Text("Arrondi des panneaux", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Slider(value = corner, onValueChange = { corner = it }, valueRange = 8f..40f)
                            Text("${corner.toInt()} dp", color = Muted)
                            Spacer(Modifier.height(4.dp))
                            Text("Thème", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.SYSTEM).forEach { mode ->
                                    val chosen = theme == mode
                                    Box(Modifier.clip(CircleShape)
                                        .background(if (chosen) Accent.copy(alpha = 0.2f) else Raised)
                                        .border(1.dp, if (chosen) Accent else Color.Transparent, CircleShape)
                                        .onFocusChanged { if (it.isFocused) theme = mode }
                                        .focusable().padding(horizontal = 12.dp, vertical = 9.dp)) {
                                        Text(mode.name, color = if (chosen) Accent else Color.White,
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Text("Contrat actif", color = Accent, fontWeight = FontWeight.Bold)
                            Text("Menu ${tokens.menus.widthDp.toInt()} × ${tokens.menus.heightDp.toInt()} dp  •  Rayon ${tokens.menus.cornerRadiusDp.toInt()} dp",
                                color = Muted, style = MaterialTheme.typography.bodySmall)
                            Text("Onglet sélectionné : ${tabs[selected]}", color = Color.White,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Kotlin · Jetpack Compose · Core indépendant d’Android", color = Muted,
                        style = MaterialTheme.typography.labelSmall)
                    Text("Focus : ${tabs[focused]}   •   API ${android.os.Build.VERSION.SDK_INT}",
                        color = Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(title: String, primary: String, secondary: String, modifier: Modifier = Modifier) {
    Surface(modifier.height(112.dp), color = Raised, shape = RoundedCornerShape(20.dp), tonalElevation = 2.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.Center) {
            Text(title, color = Accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(primary, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(secondary, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}
