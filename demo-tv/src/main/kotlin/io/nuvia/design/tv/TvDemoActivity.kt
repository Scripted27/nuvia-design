package io.nuvia.design.tv

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EffectFallback
import io.nuvia.design.core.IconShape
import io.nuvia.design.core.IconTokens
import io.nuvia.design.core.MenuTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.ResolvedSurfaceEffects
import io.nuvia.design.core.SurfaceEffectSpec
import io.nuvia.design.core.TabFocusPolicy
import io.nuvia.design.core.TabNavigationEvent
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.core.reduceTabNavigation
import io.nuvia.design.core.resolve

private const val TAG = "NuviaDesignTvDemo"
private val Ink = Color(0xFF080D18)
private val Panel = Color(0xFF142238)
private val Raised = Color(0xFF20384A)
private val Accent = Color(0xFF78D7C2)
private val Muted = Color(0xFFB2C0D2)

class TvDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TvDemoScreen() }
    }
}

private data class TvTab(val id: String, val label: String)

@Composable
private fun TvDemoScreen() {
    val tabs = remember {
        listOf(
            TvTab("home", "Accueil"),
            TvTab("library", "Bibliothèque"),
            TvTab("discover", "Découvrir"),
            TvTab("settings", "Réglages"),
        )
    }
    val requesters = remember(tabs) { tabs.map { FocusRequester() } }
    var navigation by remember {
        mutableStateOf(TabNavigationState(selectedTabId = "home"))
    }
    val selected = tabs.firstOrNull { it.id == navigation.selectedTabId } ?: tabs.first()
    val tokens: DesignTokens = remember {
        DesignTokens(
            icons = IconTokens(sizeDp = 40f, shape = IconShape.ROUNDED),
            menus = MenuTokens(widthDp = 544f, heightDp = 720f, cornerRadiusDp = 24f),
            themeMode = ThemeMode.DARK,
        )
    }
    val effects: ResolvedSurfaceEffects = remember {
        SurfaceEffectSpec(
            blurRadiusDp = 22f,
            opacity = 0.88f,
            fallback = EffectFallback.TRANSLUCENT_TINT,
        ).resolve(RenderCapabilities(supportsBlur = false, supportsTransparency = false))
    }

    LaunchedEffect(requesters) {
        requesters.first().requestFocus()
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink,
        surface = Panel,
        primary = Accent,
        onBackground = Color.White,
        onSurface = Color.White,
    )) {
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
                        Modifier.clip(RoundedCornerShape(24.dp))
                            .background(Raised)
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        color = Accent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    Modifier.fillMaxWidth().focusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val focused = navigation.focusedTabId == tab.id
                        Box(
                            Modifier.focusRequester(requesters[index])
                                .onFocusChanged { focus ->
                                    if (focus.isFocused) {
                                        navigation = reduceTabNavigation(
                                            navigation,
                                            TabNavigationEvent.Focus(tab.id),
                                            TabFocusPolicy.FOCUS_SELECT,
                                        )
                                        Log.i(TAG, "focused_tab=" + tab.id + ";selected_tab=" + tab.id)
                                    }
                                }
                                .onKeyEvent { event ->
                                    if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                                        navigation = reduceTabNavigation(
                                            navigation,
                                            TabNavigationEvent.Activate(tab.id),
                                            TabFocusPolicy.FOCUS_SELECT,
                                        )
                                        true
                                    } else {
                                        false
                                    }
                                }
                                .focusable()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (focused) Accent.copy(alpha = 0.18f) else Panel)
                                .border(
                                    width = if (focused) 3.dp else 1.dp,
                                    color = if (focused) Accent else Color(0xFF40536B),
                                    shape = RoundedCornerShape(18.dp),
                                )
                                .padding(horizontal = 28.dp, vertical = 18.dp)
                        ) {
                            Text(
                                tab.label,
                                color = if (focused) Accent else Color.White,
                                fontSize = 18.sp,
                                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(30.dp),
                ) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Text(
                            "Un contrat portable, un vrai rendu TV.",
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Le focus D-pad sélectionne immédiatement l'onglet. Le moteur fournit les tokens, la politique de navigation et le repli des effets.",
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

                    Column(
                        Modifier.width(460.dp)
                            .clip(RoundedCornerShape(tokens.menus.cornerRadiusDp.dp))
                            .background(Panel.copy(alpha = 0.96f))
                            .border(1.dp, Color(0xFF40536B), RoundedCornerShape(tokens.menus.cornerRadiusDp.dp))
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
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
