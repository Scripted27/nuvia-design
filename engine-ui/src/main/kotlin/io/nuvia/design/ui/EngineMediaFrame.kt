package io.nuvia.design.ui

import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.nuvia.design.core.EngineAspectRatio
import io.nuvia.design.core.EngineMediaState
import io.nuvia.design.core.EngineMediaSurfaceKind
import io.nuvia.design.core.EngineMediaTokens

/**
 * Generic multimedia frame (NUV-PIS-004).
 *
 * The engine provides the frame: aspect ratio, clipping, focus visual,
 * state presentation (loading/buffering/paused/error/unavailable), tokens,
 * accessibility and reduced-motion handling. The host provides the content
 * through [content] — Compose, or an AndroidView hosting its own surface
 * (player view, TV input view, SurfaceView/TextureView). The engine never
 * creates a player, never decodes media and never interferes with
 * protected surfaces: clipping and overlays are drawn by Compose around
 * the host surface, and a SurfaceView keeps its own compositing rules
 * (it is not clipped by Compose corners on all platform versions, which
 * the host must validate on device).
 *
 * Focus: when [focusable] is true the frame is a single D-pad stop with a
 * visible scale+border; Enter/DPadCenter activates exactly once per key-up,
 * touch click remains available. When false, focus passes to neighbours
 * and the host content keeps any focus behaviour of its own.
 */
@Composable
fun EngineMediaFrame(
    state: EngineMediaState,
    contentDescription: String,
    modifier: Modifier = Modifier,
    aspectRatio: EngineAspectRatio? = EngineAspectRatio.WIDESCREEN_16_9,
    surfaceKind: EngineMediaSurfaceKind = EngineMediaSurfaceKind.COMPOSE,
    focusable: Boolean = true,
    enabled: Boolean = true,
    requestInitialFocus: Boolean = false,
    tokens: EngineMediaTokens = EngineMediaTokens(),
    stateMessage: String? = null,
    onActivate: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    LaunchedEffect(requestInitialFocus, focusable, enabled) {
        if (requestInitialFocus && focusable && enabled) {
            runCatching { requester.requestFocus() }
        }
    }
    val scale by animateFloatAsState(
        targetValue = tokens.scaleFor(focused, enabled && focusable),
        animationSpec = tween(durationMillis = tokens.effectiveAnimationDurationMs),
        label = "engineMediaFocusScale",
    )
    val shape = RoundedCornerShape(tokens.cornerRadiusDp.dp)
    val interactive = focusable && enabled
    Box(
        modifier = modifier
            .then(if (aspectRatio != null) Modifier.aspectRatio(aspectRatio.ratio) else Modifier)
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                width = if (focused && interactive) tokens.borderWidthDp.dp else 0.dp,
                color = if (focused && interactive) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = shape,
            )
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (interactive && onActivate != null &&
                    event.type == KeyEventType.KeyUp &&
                    (event.key == Key.Enter || event.key == Key.DirectionCenter)
                ) {
                    onActivate()
                    true
                } else {
                    false
                }
            }
            .then(
                if (onActivate != null) {
                    Modifier.clickable(enabled = interactive) { onActivate() }
                } else {
                    Modifier
                },
            )
            .focusable(enabled = interactive)
            .semantics {
                this.contentDescription = contentDescription
                if (onActivate != null) role = Role.Button
            },
    ) {
        // Lifecycle contract (NUV-PIS-008): host content is composed only
        // while it can legitimately present or load. IDLE/ERROR/UNAVAILABLE
        // dispose the slot instead of hiding it under an opaque overlay, so
        // an AndroidView/TvView/player owned by the host is released and no
        // residual frame, audio or surface survives behind the fallback.
        // LOADING/BUFFERING/PAUSED keep the slot: the host is preparing or
        // holding a presentable frame. Returning to an active state
        // composes a fresh slot; the host re-creates its surface.
        if (state == EngineMediaState.PRESENTING ||
            state == EngineMediaState.LOADING ||
            state == EngineMediaState.BUFFERING ||
            state == EngineMediaState.PAUSED
        ) {
            content()
        }
        EngineMediaStateOverlay(state = state, message = stateMessage)
    }
}

/**
 * AndroidView variant: the host creates and owns the [View] (for example a
 * player surface or a TV input view). [surfaceKind] documents what the host
 * placed inside; the engine does not inspect or capture the surface.
 */
@Composable
fun <T : View> EngineMediaFrame(
    state: EngineMediaState,
    contentDescription: String,
    factory: (android.content.Context) -> T,
    modifier: Modifier = Modifier,
    aspectRatio: EngineAspectRatio? = EngineAspectRatio.WIDESCREEN_16_9,
    surfaceKind: EngineMediaSurfaceKind = EngineMediaSurfaceKind.ANDROID_VIEW,
    focusable: Boolean = true,
    enabled: Boolean = true,
    requestInitialFocus: Boolean = false,
    tokens: EngineMediaTokens = EngineMediaTokens(),
    stateMessage: String? = null,
    onActivate: (() -> Unit)? = null,
    update: (T) -> Unit = {},
) {
    EngineMediaFrame(
        state = state,
        contentDescription = contentDescription,
        modifier = modifier,
        aspectRatio = aspectRatio,
        surfaceKind = surfaceKind,
        focusable = focusable,
        enabled = enabled,
        requestInitialFocus = requestInitialFocus,
        tokens = tokens,
        stateMessage = stateMessage,
        onActivate = onActivate,
    ) {
        AndroidView(factory = factory, update = update, modifier = Modifier.fillMaxSize())
    }
}

/** State presentation drawn above the host content; never captures focus. */
@Composable
private fun BoxScope.EngineMediaStateOverlay(state: EngineMediaState, message: String?) {
    when (state) {
        EngineMediaState.PRESENTING -> Unit
        EngineMediaState.LOADING, EngineMediaState.BUFFERING -> {
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f))
                    .semantics { contentDescription = message ?: LocalEngineStrings.current.mediaLoading },
                contentAlignment = Alignment.Center,
            ) {
                if (!EnginePremium.renderProfile().reduceMotion) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        EngineMediaState.PAUSED -> {
            EngineBadge(
                text = message ?: "Pause",
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            )
        }
        EngineMediaState.IDLE, EngineMediaState.ERROR, EngineMediaState.UNAVAILABLE -> {
            val strings = LocalEngineStrings.current
            val fallback = when (state) {
                EngineMediaState.IDLE -> strings.mediaIdle
                EngineMediaState.ERROR -> strings.mediaError
                else -> strings.mediaUnavailable
            }
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .semantics { contentDescription = message ?: fallback },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = message ?: fallback,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
}
