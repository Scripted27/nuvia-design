package io.nuvia.design.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.HeroAction
import io.nuvia.design.core.HeroArtwork
import io.nuvia.design.core.HeroContentState
import io.nuvia.design.core.HeroItem
import io.nuvia.design.core.TabFocusPolicy
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.ui.EngineTab
import io.nuvia.design.ui.EngineTabBar
import io.nuvia.design.ui.EngineText
import io.nuvia.design.ui.EngineTheme
import io.nuvia.design.ui.HeroBannerState

/**
 * Minimal, client-independent integration example.
 *
 * The host owns content and artwork rendering. The engine owns theme tokens,
 * tab focus behaviour and the Hero presentation contract. No launcher
 * business logic and no client package are referenced here.
 */
@Composable
internal fun MinimalIntegrationExample() {
    val tabs = remember {
        listOf(
            EngineTab(id = "home", label = "Accueil"),
            EngineTab(id = "library", label = "Bibliothèque"),
            EngineTab(id = "settings", label = "Réglages"),
        )
    }
    var navigation by remember {
        mutableStateOf(TabNavigationState(selectedTabId = tabs.first().id))
    }
    val heroState = remember {
        HeroContentState.Ready(
            items = listOf(
                HeroItem(
                    id = "example-1",
                    artwork = HeroArtwork(
                        id = "example-art-1",
                        uri = "fixture://example/one",
                        contentDescription = "Visuel d'exemple",
                    ),
                    title = "Exemple moteur",
                    actions = listOf(HeroAction(id = "open", label = "Ouvrir")),
                ),
            ),
        )
    }

    EngineTheme(
        tokens = DesignTokens(themeMode = ThemeMode.DARK),
        appearance = ThemeAppearanceTokens(blurRadiusDp = 18f, materialOpacity = 0.92f),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            EngineTabBar(
                tabs = tabs,
                navigation = navigation,
                onNavigationChange = { navigation = it },
                policy = TabFocusPolicy.FOCUS_SELECT,
                requestInitialFocus = true,
            )
            HeroBannerState(
                state = heroState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp),
                artworkContent = { _, modifier ->
                    // The host supplies its decoded artwork here. This example
                    // intentionally uses a plain surface instead of a client asset.
                    Box(modifier = modifier.background(Color(0xFF142238)))
                },
            )
            EngineText(text = "Onglet sélectionné : ${navigation.selectedTabId}")
        }
    }
}
