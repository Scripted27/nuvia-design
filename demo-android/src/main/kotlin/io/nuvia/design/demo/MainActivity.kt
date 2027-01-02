package io.nuvia.design.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EffectFallback
import io.nuvia.design.core.IconShape
import io.nuvia.design.core.IconTokens
import io.nuvia.design.core.MenuTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.SurfaceEffectSpec
import io.nuvia.design.core.TabFocusPolicy
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.core.resolve
import io.nuvia.design.ui.EnginePanel
import io.nuvia.design.core.TabBarPlacement
import io.nuvia.design.core.TabPresentationTokens
import io.nuvia.design.core.ColorPalettes
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.TypographyCustomizationTokens
import io.nuvia.design.core.MenuBackdropMode
import io.nuvia.design.core.MenuPlacement
import io.nuvia.design.core.MenuPresentationTokens
import io.nuvia.design.core.VisualTokens
import io.nuvia.design.ui.EngineTabPresentationSurface
import io.nuvia.design.ui.EngineCustomizationPanel
import io.nuvia.design.ui.EngineBackdropMenuDialog
import io.nuvia.design.ui.EngineTab
import io.nuvia.design.ui.EngineTabBar
import io.nuvia.design.ui.EngineTheme

class MainActivity : ComponentActivity() {
    private lateinit var physicalSelection: HostPhysicalSelectionController
    private lateinit var capabilityObserver: HostCapabilityObserver
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        capabilityObserver = HostCapabilityObserver(this)
        capabilityObserver.start()
        physicalSelection = HostPhysicalSelectionController(this, capabilityObserver)
        setContent { EngineDemoApp(physicalSelection) }
        physicalSelection.showFirstRunIfNeeded()
    }

    override fun onDestroy() {
        if (::physicalSelection.isInitialized) physicalSelection.close()
        if (::capabilityObserver.isInitialized) capabilityObserver.close()
        super.onDestroy()
    }
}

private val Ink = Color(0xFF080D18)
private val Panel = Color(0xFF121D30)
private val Raised = Color(0xFF1A2940)
private val Accent = Color(0xFF78D7C2)
private val Muted = Color(0xFF9BAAC0)

@Composable
private fun EngineDemoApp(physicalSelection: HostPhysicalSelectionController) {
    var iconSize by remember { mutableFloatStateOf(40f) }
    var corner by remember { mutableFloatStateOf(26f) }
    var theme by remember { mutableStateOf(ThemeMode.DARK) }
    var appearance by remember { mutableStateOf(ThemeAppearanceTokens()) }
    var palette by remember { mutableStateOf(ColorPalettes.dark) }
    var typography by remember { mutableStateOf(TypographyCustomizationTokens()) }
    var tabPresentation by remember { mutableStateOf(TabPresentationTokens()) }
    var menuPresentation by remember { mutableStateOf(MenuPresentationTokens()) }
    var showBackdropMenu by remember { mutableStateOf(false) }
    val tabs = remember {
        listOf(
            EngineTab("home", "Accueil"),
            EngineTab("library", "Bibliothèque"),
            EngineTab("discover", "Découvrir"),
            EngineTab("settings", "Réglages"),
        )
    }
    var navigation by remember {
        mutableStateOf(TabNavigationState(selectedTabId = "home"))
    }
    val selectedLabel = tabs.firstOrNull { it.id == navigation.selectedTabId }?.label ?: tabs.first().label
    val tokens = remember(iconSize, corner, theme) {
        DesignTokens(
            icons = IconTokens(iconSize, IconShape.ROUNDED),
            menus = MenuTokens(620f, 640f, corner),
            themeMode = theme,
        )
    }
    val effects = remember {
        SurfaceEffectSpec(
            blurRadiusDp = 0f,
            opacity = 0.96f,
            fallback = EffectFallback.TRANSLUCENT_TINT,
        ).resolve(RenderCapabilities(supportsBlur = false, supportsTransparency = true))
    }
    val colorScheme = when (theme) {
        ThemeMode.DARK -> darkColorScheme(
            background = Ink, surface = Panel, primary = Accent,
            onBackground = Color(0xFFF3F7FC), onSurface = Color(0xFFF3F7FC),
        )
        ThemeMode.LIGHT -> lightColorScheme(
            background = Color(0xFFF4F5F7), surface = Color.White, primary = Color(0xFF245A50),
            onBackground = Ink, onSurface = Ink,
        )
        ThemeMode.SYSTEM -> null
    }

    EngineTheme(
        tokens = tokens,
        visualTokens = VisualTokens(
            lightColors = if (theme == ThemeMode.LIGHT) palette else ColorPalettes.light,
            darkColors = if (theme == ThemeMode.DARK) palette else ColorPalettes.dark,
        ),
        appearance = appearance,
        typographyCustomization = typography,
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(Ink, Color(0xFF101D32), Color(0xFF17283C))))
                .padding(horizontal = 42.dp, vertical = 30.dp)
        ) {
            val panelWidth = (maxWidth * 0.39f).coerceAtMost(tokens.menus.widthDp.dp)
            val verticalRail = tabPresentation.placement == TabBarPlacement.START || tabPresentation.placement == TabBarPlacement.END
            Column(
                Modifier.fillMaxSize().then(
                    when (tabPresentation.placement) {
                        TabBarPlacement.START -> Modifier.padding(start = 144.dp)
                        TabBarPlacement.END -> Modifier.padding(end = 144.dp)
                        else -> Modifier
                    },
                ),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("NUVIA", color = Color.White, fontWeight = FontWeight.Black)
                        Text("DESIGN ENGINE  /  RENDU COMPOSE", color = Accent)
                    }
                    Box(Modifier.clip(CircleShape).background(Color(0xFF20384A))) {
                        Text(
                            "DÉMO AUTONOME  •  0.1.0",
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            color = Accent,
                        )
                    }
                }
                Spacer(Modifier.height(26.dp))
                if (!verticalRail) {
                    EngineTabPresentationSurface(
                        tokens = tabPresentation,
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                    ) {
                        EngineTabBar(
                        tabs = tabs,
                        navigation = navigation,
                        onNavigationChange = { navigation = it },
                        policy = TabFocusPolicy.FOCUS_SELECT,
                        modifier = Modifier.fillMaxWidth(),
                        )
                    }
    
                }
                Spacer(Modifier.height(24.dp))
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(
                        Modifier.weight(1.15f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (navigation.selectedTabId == "settings") {
                            Button(onClick = physicalSelection::showChooser) {
                                Text("Type physique : ${physicalSelection.summary}")
                            }
                            Button(onClick = physicalSelection::showDiagnostic) { Text("Diagnostic") }
                        }
                        Text(
                            "Un moteur. Des interfaces cohérentes.",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Les mêmes composants Compose pilotent les onglets, les dimensions, le thème et le focus sur mobile et TV.",
                            color = Muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FeatureCard("TOKENS", "Icônes ${iconSize.toInt()} dp", "Forme arrondie", Modifier.weight(1f))
                            FeatureCard("FOCUS TV", "Sélection au focus", "Sans appuyer sur OK", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            FeatureCard("EFFETS", "Repli explicite", "Surface lisible", Modifier.weight(1f))
                            FeatureCard("PRÉCHARGEMENT", "Budget borné", "Voisins adjacents", Modifier.weight(1f))
                        }
                    }
                    EnginePanel(
                        tokens = tokens,
                        opacity = effects.opacity,
                        modifier = Modifier.fillMaxHeight(),
                        width = panelWidth,
                        maxHeight = tokens.menus.heightDp.dp,
                        containerColor = Panel,
                        borderColor = Color(0xFF34445A),
                        contentPadding = PaddingValues(24.dp),
                    ) {
                        Text("PERSONNALISATION", color = Accent, fontWeight = FontWeight.Bold)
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
                                Box(
                                    Modifier.clip(CircleShape)
                                        .background(if (chosen) Accent.copy(alpha = 0.2f) else Raised)
                                        .border(1.dp, if (chosen) Accent else Color.Transparent, CircleShape)
                                        .clickable { theme = mode }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Text(mode.name, color = if (chosen) Accent else Color.White)
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("Contrat actif", color = Accent, fontWeight = FontWeight.Bold)
                        Text(
                            "Menu ${tokens.menus.widthDp.toInt()} × ${tokens.menus.heightDp.toInt()} dp  •  Rayon ${tokens.menus.cornerRadiusDp.toInt()} dp",
                            color = Muted,
                        )
                        Text("Onglet sélectionné : $selectedLabel", color = Color.White)
                        EngineCustomizationPanel(
                            appearance = appearance, onAppearanceChange = { appearance = it },
                            palette = palette, onPaletteChange = { palette = it },
                            typography = typography, onTypographyChange = { typography = it },
                            tabs = tabPresentation, onTabsChange = { tabPresentation = it },
                            menu = menuPresentation, onMenuChange = { menuPresentation = it },
                        )
                        Button(onClick = { showBackdropMenu = true }) { Text("Ouvrir menu flouté") }
                        EngineBackdropMenuDialog(
                            visible = showBackdropMenu, tokens = menuPresentation,
                            onDismissRequest = { showBackdropMenu = false },
                        ) {
                            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Menu avec flou arrière natif", color = Color.White, fontWeight = FontWeight.Bold)
                                Text("Les contrôles restent nets.", color = Color.White)
                                Button(onClick = { showBackdropMenu = false }) { Text("Fermer") }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Kotlin pur pour les contrats • Compose partagé • démo indépendante • aucun code Nuvia importé",
                    color = Muted,
                )
            }
            if (verticalRail) {
                EngineTabPresentationSurface(tokens = tabPresentation, modifier = Modifier.fillMaxSize()) {
                    EngineTabBar(
                        tabs = tabs,
                        navigation = navigation,
                        onNavigationChange = { navigation = it },
                        policy = TabFocusPolicy.FOCUS_SELECT,
                        modifier = Modifier.width(140.dp).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(title: String, value: String, detail: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(Raised)
            .border(1.dp, Color(0xFF34445A), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(title, color = Accent, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold)
        Text(detail, color = Muted)
    }
}

