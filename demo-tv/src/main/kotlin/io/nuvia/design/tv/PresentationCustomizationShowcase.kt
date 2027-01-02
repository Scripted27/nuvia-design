package io.nuvia.design.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.MenuBackdropMode
import io.nuvia.design.core.MenuPlacement
import io.nuvia.design.core.MenuPresentationTokens
import io.nuvia.design.core.TabBarPlacement
import io.nuvia.design.core.TabPresentationTokens
import io.nuvia.design.ui.EngineBlurredBackdropPreview
import io.nuvia.design.ui.EngineMenuPresentationSurface
import io.nuvia.design.ui.EngineTabPresentationSurface

/** Visible, interactive TV showcase for tab placement and menu material choices. */
@Composable
fun PresentationCustomizationShowcase() {
    var tabIndex by remember { mutableIntStateOf(0) }
    var menuIndex by remember { mutableIntStateOf(0) }
    var opacityIndex by remember { mutableIntStateOf(2) }
    val placements = TabBarPlacement.entries
    val menuModes = MenuBackdropMode.entries
    val opacities = listOf(0f, 0.25f, 0.55f, 0.85f, 1f)
    val opacity = opacities[opacityIndex]
    val tab = TabPresentationTokens(
        placement = placements[tabIndex],
        backgroundArgb = 0xFF24496BL,
        backgroundOpacity = opacity,
        offsetXDp = 10f,
        offsetYDp = 10f,
        cornerRadiusDp = 16f,
        borderArgb = 0xFF8DBBDFL,
    )
    val menu = MenuPresentationTokens(
        placement = if (menuIndex % 2 == 0) MenuPlacement.FIXED else MenuPlacement.FLOATING,
        backdropMode = menuModes[menuIndex % menuModes.size],
        surfaceArgb = 0xFF17283BL,
        surfaceOpacity = opacity,
        blurRadiusDp = 24f,
        widthDp = 270f,
        borderArgb = 0xFF8DBBDFL,
        textArgb = 0xFFFFFFFFL,
        focusArgb = 0xFF80E4C8L,
    )
    Box(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(Color(0xFF172B45), Color(0xFF315D70), Color(0xFF9B654B))))
            .padding(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("PERSONNALISATION ONGlets / MENUS", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { tabIndex = (tabIndex + 1) % placements.size }) {
                    Text("Position : ${placements[tabIndex]}")
                }
                Button(onClick = { opacityIndex = (opacityIndex + 1) % opacities.size }) {
                    Text("Opacité : ${(opacity * 100).toInt()} %")
                }
                Button(onClick = { menuIndex = (menuIndex + 1) % 6 }) {
                    Text("Menu : ${menuModes[menuIndex % menuModes.size]}")
                }
            }
            EngineTabPresentationSurface(
                tokens = tab,
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(top = 4.dp),
            ) {
                Text("ONGLETS — ${placements[tabIndex]} / fond libre", color = Color.White,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
            }
            EngineMenuPresentationSurface(
                tokens = menu,
                modifier = Modifier.fillMaxWidth().height(144.dp).padding(top = 8.dp),
                backdropPreview = { radius ->
                    EngineBlurredBackdropPreview(radiusDp = radius) {
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.linearGradient(listOf(Color(0xFF24496B), Color(0xFF9B654B), Color(0xFF315D70))),
                            ),
                        ) {
                            Text(
                                if (radius > 0f) "APERÇU FLOUTÉ — rayon " + radius.toInt() + " dp" else "IMAGE VISIBLE — aperçu net",
                                color = Color.White,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                },
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("MENU ${menu.placement}", color = Color.White)
                    Text("Mode : ${menu.backdropMode}", color = Color(0xFF80E4C8))
                    Text("Flou demandé : 24 dp • opacité ${(opacity * 100).toInt()} %", color = Color.White)
                    Text("Sans renderer backdrop fourni : repli opaque si flou demandé.", color = Color.White)
                }
            }
        }
    }
}
