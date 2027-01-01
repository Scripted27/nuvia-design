package io.nuvia.design.tv

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.nuvia.design.core.EngineAspectRatio
import io.nuvia.design.core.EngineMediaState
import io.nuvia.design.core.EngineMediaSurfaceKind
import io.nuvia.design.ui.EngineButton
import io.nuvia.design.ui.EngineMediaFrame

/**
 * Compilable host integration example for Amande (NUV-PIS-004).
 *
 * The host owns the surface and drives the state; the engine owns the
 * frame, focus and state presentation. A real host replaces the plain
 * [SurfaceView] placeholder with its own player/TV-input view and maps
 * its playback callbacks onto [EngineMediaState].
 */
@Composable
fun MediaIntegrationExample() {
    var state by remember { mutableStateOf(EngineMediaState.LOADING) }
    Column(Modifier.fillMaxSize()) {
        EngineMediaFrame(
            state = state,
            contentDescription = "Aperçu média de l'hôte",
            factory = { context -> SurfaceView(context) },
            surfaceKind = EngineMediaSurfaceKind.SURFACE_VIEW,
            aspectRatio = EngineAspectRatio.WIDESCREEN_16_9,
            modifier = Modifier.fillMaxWidth(),
            requestInitialFocus = true,
            onActivate = {
                state = if (state == EngineMediaState.PRESENTING) {
                    EngineMediaState.PAUSED
                } else {
                    EngineMediaState.PRESENTING
                }
            },
        )
        EngineButton(
            label = "Simuler le chargement terminé",
            onClick = { state = EngineMediaState.PRESENTING },
        )
        // Compose-slot variant: host draws anything, engine frames it.
        EngineMediaFrame(
            state = EngineMediaState.IDLE,
            contentDescription = "Emplacement média vide",
            modifier = Modifier.fillMaxWidth(),
            focusable = false,
        ) {
            Box(Modifier.fillMaxSize().background(Color(0xFF142238)))
        }
    }
}
