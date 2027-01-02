package io.nuvia.design.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.EngineAdvancedFocusTokens
import io.nuvia.design.core.EngineBackdropKind
import io.nuvia.design.core.EngineBackdropTokens
import io.nuvia.design.core.EngineMaterialKind
import io.nuvia.design.core.EngineMaterialTokens
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.EngineTransitionKind
import io.nuvia.design.core.EngineTransitionTokens
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.adaptiveForegroundArgb
import io.nuvia.design.core.resolve

/**
 * Premium visual layer (NUV-PIS-005): glass materials, generic backdrops,
 * advanced focus and reusable transitions, all driven by engine-core tokens
 * and the active [EngineTheme]. No second theme system: colors come from
 * MaterialTheme, which EngineTheme already resolves from VisualTokens and
 * ThemeAppearanceTokens. The engine never downloads, stores or plays media
 * and never captures protected/native surfaces.
 */

internal val LocalEngineRenderProfile = staticCompositionLocalOf { EngineRenderProfileTokens() }

/** Access to the render profile provided by [EngineTheme]. */
object EnginePremium {
    @Composable
    fun renderProfile(): EngineRenderProfileTokens = LocalEngineRenderProfile.current
}

/**
 * Renderer capabilities of this device. Blur via RenderEffect needs API 31+;
 * below that, materials resolve to their translucent/solid fallback instead
 * of pretending a backdrop blur happened.
 */
@Composable
fun rememberEngineRenderCapabilities(): RenderCapabilities = remember {
    RenderCapabilities(
        supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        supportsTransparency = true,
    )
}

/**
 * Translucent / glass material surface with gradient, luminous border,
 * shadow depth and adaptive-contrast content color. The blur is applied to
 * the surface's own decorative layer; it is not a cross-window backdrop
 * blur, and [EngineMaterialTokens.resolve] reports the fallback honestly.
 */
@Composable
fun EngineMaterialSurface(
    modifier: Modifier = Modifier,
    material: EngineMaterialTokens = EnginePremium.renderProfile().material,
    capabilities: RenderCapabilities = rememberEngineRenderCapabilities(),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RoundedCornerShape(24.dp),
    contentDescription: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    // A REDUCED profile caps even an explicit glass material: no blur,
    // translucent tint only (D7).
    val profile = EnginePremium.renderProfile()
    val effectiveMaterial = if (profile.profile == EngineRenderProfile.REDUCED) {
        material.copy(kind = EngineMaterialKind.TRANSLUCENT, blurRadiusDp = 0f, depthDp = 0f)
    } else {
        material
    }
    val resolved = remember(effectiveMaterial, capabilities) { effectiveMaterial.resolve(capabilities) }
    val base = containerColor.copy(alpha = resolved.opacity)
    val gradient = Brush.verticalGradient(
        colors = listOf(
            lerp(base, Color.White, resolved.gradientIntensity * 0.35f),
            base,
            lerp(base, Color.Black, resolved.gradientIntensity * 0.35f),
        ),
    )
    val contentColor = if (resolved.adaptiveContrast) {
        Color(
            adaptiveForegroundArgb(
                backgroundArgb = containerColor.toArgb().toLong() and 0xFFFFFFFFL,
                lightArgb = 0xFFFFFFFFL,
                darkArgb = 0xFF000000L,
            ).toInt(),
        )
    } else {
        LocalContentColor.current
    }
    Box(
        modifier = modifier
            .shadow(resolved.shadowElevationDp.dp, shape)
            .clip(shape)
            .background(gradient)
            .border(
                width = resolved.luminousBorderWidthDp.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = resolved.luminousBorderAlpha),
                shape = shape,
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        if (resolved.blurRadiusDp > 0f) {
            // Decorative glass layer only; content stays sharp above it.
            Box(
                Modifier
                    .fillMaxSize()
                    .blur(resolved.blurRadiusDp.dp)
                    .background(gradient),
            )
        }
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Generic backdrop: solid, gradient, or host-supplied content (image, video
 * surface, anything the host owns) under an engine scrim. The engine does
 * not download, store, decode or play the host content.
 */
@Composable
fun EngineBackdrop(
    modifier: Modifier = Modifier,
    tokens: EngineBackdropTokens = EnginePremium.renderProfile().backdrop,
    hostContent: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val background = MaterialTheme.colorScheme.background
    Box(modifier = modifier.background(background)) {
        if (tokens.kind == EngineBackdropKind.HOST_CONTENT) {
            hostContent?.invoke(this)
        }
        val overlay = when (tokens.kind) {
            EngineBackdropKind.SOLID -> Brush.verticalGradient(listOf(background, background))
            EngineBackdropKind.GRADIENT, EngineBackdropKind.HOST_CONTENT -> Brush.verticalGradient(
                colors = listOf(
                    lerp(background, MaterialTheme.colorScheme.primary, tokens.gradientIntensity * 0.4f)
                        .copy(alpha = 1f - tokens.scrimAlpha * 0.5f),
                    background.copy(alpha = tokens.scrimAlpha),
                    background,
                ),
            )
        }
        Box(Modifier.fillMaxSize().background(overlay))
        content()
    }
}

/**
 * Advanced focus frame: halo, outline, scale, elevation and brightness,
 * all configurable and all visible with animation duration 0 (reduced
 * motion). Wrap any focusable content; focus state stays owned by caller.
 */
@Composable
fun EngineFocusFrame(
    focused: Boolean,
    modifier: Modifier = Modifier,
    tokens: EngineAdvancedFocusTokens = EnginePremium.renderProfile().focus,
    shape: Shape = RoundedCornerShape(18.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    // Disabled focus animation / reduced motion always wins, even when the
    // caller passes explicit tokens: duration resolves to 0, halo stays visible.
    val effectiveTokens = tokens.resolve(EnginePremium.renderProfile().reduceMotion)
    val scale by animateFloatAsState(
        targetValue = if (focused) effectiveTokens.focusedScale else 1f,
        animationSpec = tween(durationMillis = effectiveTokens.animationDurationMs),
        label = "engineAdvancedFocusScale",
    )
    val focusColor = tokens.focusedColorArgb?.let { Color(it.toInt()) }
        ?: MaterialTheme.colorScheme.primary
    val unfocusedColor = tokens.unfocusedColorArgb?.let { Color(it.toInt()) }
        ?: MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .graphicsLayer(scaleX = scale, scaleY = scale)
            .shadow(if (focused) effectiveTokens.elevationDp.dp else 0.dp, shape)
            .border(
                width = if (focused) effectiveTokens.haloWidthDp.dp else 0.dp,
                color = if (focused) {
                    focusColor.copy(alpha = effectiveTokens.haloAlpha * effectiveTokens.intensity)
                } else {
                    Color.Transparent
                },
                shape = shape,
            )
            .padding(effectiveTokens.haloWidthDp.dp)
            .clip(shape)
            .border(
                width = effectiveTokens.outlineWidthDp.dp,
                color = if (focused) focusColor else unfocusedColor.copy(alpha = 0.4f),
                shape = shape,
            ),
    ) {
        content()
        if (focused && effectiveTokens.brightnessBoost > 0f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = effectiveTokens.brightnessBoost * effectiveTokens.intensity)),
            )
        }
    }
}

/** Reusable enter/exit transition; reduced motion resolves to instant. */
@Composable
fun EngineAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    tokens: EngineTransitionTokens = EngineTransitionTokens(),
    content: @Composable () -> Unit,
) {
    // Reduced motion always wins, including over explicit caller tokens
    // (same rule as EngineFocusFrame, NUV-PIS-006/008).
    val effectiveTokens = tokens.resolve(EnginePremium.renderProfile().reduceMotion)
    val spec = tween<Float>(durationMillis = effectiveTokens.durationMs)
    val enter = when (effectiveTokens.kind) {
        EngineTransitionKind.NONE -> fadeIn(tween(0))
        EngineTransitionKind.FADE -> fadeIn(spec)
        EngineTransitionKind.SLIDE -> slideInVertically(tween(effectiveTokens.durationMs)) {
            (it * effectiveTokens.slideFraction).toInt()
        }
        EngineTransitionKind.SCALE -> scaleIn(spec, initialScale = effectiveTokens.scaleFrom)
        EngineTransitionKind.FADE_SLIDE -> fadeIn(spec) + slideInVertically(tween(effectiveTokens.durationMs)) {
            (it * effectiveTokens.slideFraction).toInt()
        }
    }
    val exit = when (effectiveTokens.kind) {
        EngineTransitionKind.NONE -> fadeOut(tween(0))
        EngineTransitionKind.FADE -> fadeOut(spec)
        EngineTransitionKind.SLIDE -> slideOutVertically(tween(effectiveTokens.durationMs)) {
            (it * effectiveTokens.slideFraction).toInt()
        }
        EngineTransitionKind.SCALE -> scaleOut(spec, targetScale = effectiveTokens.scaleFrom)
        EngineTransitionKind.FADE_SLIDE -> fadeOut(spec) + slideOutVertically(tween(effectiveTokens.durationMs)) {
            (it * effectiveTokens.slideFraction).toInt()
        }
    }
    AnimatedVisibility(visible = visible, modifier = modifier, enter = enter, exit = exit) {
        content()
    }
}
