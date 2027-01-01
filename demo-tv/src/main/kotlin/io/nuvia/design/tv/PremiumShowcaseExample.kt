package io.nuvia.design.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineBackdropKind
import io.nuvia.design.core.EngineBackdropTokens
import io.nuvia.design.core.EngineMaterialKind
import io.nuvia.design.core.EngineMaterialTokens
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.ui.EngineAnimatedVisibility
import io.nuvia.design.ui.EngineBackdrop
import io.nuvia.design.ui.EngineButton
import io.nuvia.design.ui.EngineFocusFrame
import io.nuvia.design.ui.EngineMaterialSurface
import io.nuvia.design.ui.EngineTheme

/**
 * Multi-configuration premium demonstrator (NUV-PIS-005, lot H).
 * Compilable example for Amande: same components under REDUCED / BALANCED /
 * ENRICHED profiles, glass material, host backdrop slot, advanced focus.
 * The host supplies backdrop content; the engine downloads/stores nothing.
 */
@Composable
fun PremiumShowcaseExample() {
    val profiles = listOf(
        EngineRenderProfile.REDUCED,
        EngineRenderProfile.BALANCED,
        EngineRenderProfile.ENRICHED,
    )
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        profiles.forEach { profile ->
            EngineTheme(
                tokens = DesignTokens(themeMode = ThemeMode.DARK),
                renderProfile = EngineRenderProfileTokens(profile = profile),
            ) {
                EngineBackdrop(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    tokens = EngineBackdropTokens(kind = EngineBackdropKind.HOST_CONTENT),
                    hostContent = {
                        // Host-owned placeholder: real hosts pass their own
                        // image/surface here; the engine never loads it.
                        Box(Modifier.fillMaxSize().semantics {
                            contentDescription = "Arrière-plan hôte $profile"
                        })
                    },
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Profil $profile")
                        EngineMaterialSurface(
                            material = EngineMaterialTokens(kind = EngineMaterialKind.GLASS),
                            contentDescription = "Surface verre $profile",
                        ) {
                            Text(
                                "Matériau verre, repli honnête si flou indisponible",
                                Modifier.padding(16.dp),
                            )
                        }
                        var focused by remember { mutableStateOf(false) }
                        EngineFocusFrame(focused = focused) {
                            Box(Modifier.size(width = 220.dp, height = 64.dp)) {
                                EngineButton(
                                    label = "Focus avancé $profile",
                                    onClick = {},
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .onFocusChanged { focused = it.isFocused },
                                )
                            }
                        }
                        EngineAnimatedVisibility(visible = true) {
                            Text("Transition réutilisable, mouvement réduit respecté")
                        }
                    }
                }
            }
        }
    }
}
