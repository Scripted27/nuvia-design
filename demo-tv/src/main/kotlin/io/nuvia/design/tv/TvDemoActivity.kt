package io.nuvia.design.tv

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EffectFallback
import io.nuvia.design.core.IconTokens
import io.nuvia.design.core.MenuTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.SurfaceEffectSpec
import io.nuvia.design.core.TabFocusPolicy
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.core.resolve
import io.nuvia.design.ui.EnginePanel
import io.nuvia.design.ui.EngineTab
import io.nuvia.design.ui.EngineTabBar
import io.nuvia.design.ui.EngineTabBarDefaults
import io.nuvia.design.ui.EngineTheme

private const val TAG = "NuviaDesignTvDemo"
private val Ink = Color(0xFF080D18)
private val Panel = Color(0xFF142238)
private val Accent = Color(0xFF78D7C2)
private val Muted = Color(0xFFB2C0D2)

class TvDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TvDemoScreen() }
    }
}

@Composable
private fun TvDemoScreen() {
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
    val selected = tabs.firstOrNull { it.id == navigation.selectedTabId } ?: tabs.first()
    val tokens = remember {
        DesignTokens(
            icons = IconTokens(),
            menus = MenuTokens(widthDp = 544f, heightDp = 720f, cornerRadiusDp = 24f),
            themeMode = ThemeMode.DARK,
        )
    }
    val effects = remember {
        SurfaceEffectSpec(
            blurRadiusDp = 22f,
            opacity = 0.88f,
            fallback = EffectFallback.TRANSLUCENT_TINT,
        ).resolve(RenderCapabilities(supportsBlur = false, supportsTransparency = false))
    }

    EngineTheme(
        tokens = tokens,
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Accent,
            onBackground = Color.White,
            onSurface = Color.White,
        ),
    ) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(Ink, Color(0xFF101D32), Color(0xFF17283C))))
                .padding(horizontal = 64.dp, vertical = 36.dp)
        ) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "NUVIA DESIGN ENGINE",
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            "ANDROID TV  /  D-PAD  /  COMPOSE",
                            color = Accent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        "DÉMO TV AUTONOME",
                        Modifier.background(Panel, RoundedCornerShape(24.dp))
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        color = Accent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                EngineTabBar(
                    tabs = tabs,
                    navigation = navigation,
                    onNavigationChange = { navigation = it },
                    policy = TabFocusPolicy.FOCUS_SELECT,
                    modifier = Modifier.fillMaxWidth(),
                    colors = EngineTabBarDefaults.colors(
                        selectedContainer = Accent.copy(alpha = 0.18f),
                        focusedContainer = Accent.copy(alpha = 0.18f),
                        border = Color(0xFF40536B),
                        focusedBorder = Accent,
                        content = Color.White,
                        selectedContent = Accent,
                    ),
                    itemSpacing = 18.dp,
                    shape = RoundedCornerShape(18.dp),
                    horizontalPadding = 28.dp,
                    verticalPadding = 18.dp,
                    fontSize = 18.sp,
                    requestInitialFocus = true,
                    onTabFocus = { id ->
                        Log.i(TAG, "focused_tab=$id;selected_tab=$id")
                    },
                )

                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(30.dp),
                ) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Text(
                            "Un contrat portable, un vrai rendu TV.",
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Le composant EngineTabBar sélectionne immédiatement l'onglet au focus D-pad. Le moteur fournit les tokens, la politique de navigation et le repli des effets.",
                            color = Muted,
                            fontSize = 20.sp,
                        )
                        Text(
                            "SELECTED_TAB=" + selected.label,
                            color = Accent,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "D-PAD : gauche / droite pour changer d'onglet  •  OK pour activer",
                            color = Muted,
                            fontSize = 15.sp,
                        )
                    }

                    EnginePanel(
                        tokens = tokens,
                        opacity = effects.opacity,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        width = tokens.menus.widthDp.dp,
                        maxHeight = tokens.menus.heightDp.dp,
                        containerColor = Panel,
                        borderColor = Color(0xFF40536B),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp),
                    ) {
                        Text("CONTRATS MOTEUR", color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Icône : " + tokens.icons.sizeDp.toInt() + " dp / " + tokens.icons.shape, color = Color.White, fontSize = 17.sp)
                        Text("Menu : " + tokens.menus.widthDp.toInt() + " × " + tokens.menus.heightDp.toInt() + " dp", color = Color.White, fontSize = 17.sp)
                        Text("Thème : " + tokens.themeMode, color = Color.White, fontSize = 17.sp)
                        Text("Flou demandé : 22 dp / opacité : 0,88", color = Muted, fontSize = 16.sp)
                        Text("Fallback actif : " + effects.usedFallback, color = Accent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("API Android TV indépendante de Nuvia TV", color = Muted, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}
