package io.nuvia.design.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.MenuBackdropMode
import io.nuvia.design.core.MenuPlacement
import io.nuvia.design.core.MenuPresentationTokens
import io.nuvia.design.core.TabBarPlacement
import io.nuvia.design.core.TabPresentationTokens
import io.nuvia.design.core.resolve

/**
 * Positions and paints a tab surface without coupling it to tab focus/navigation state.
 * Width/height of zero leave sizing to the caller's content.
 */
@Composable
fun EngineTabPresentationSurface(
    tokens: TabPresentationTokens,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        val width = if (tokens.widthDp > 0f) Modifier.width(tokens.widthDp.dp) else Modifier
        val height = if (tokens.heightDp > 0f) Modifier.height(tokens.heightDp.dp) else Modifier
        val alignment = when (tokens.placement) {
            TabBarPlacement.TOP -> Alignment.TopCenter
            TabBarPlacement.BOTTOM -> Alignment.BottomCenter
            TabBarPlacement.START -> Alignment.CenterStart
            TabBarPlacement.END -> Alignment.CenterEnd
            TabBarPlacement.FLOATING -> Alignment.TopEnd
        }
        CompositionLocalProvider(LocalEngineTabVertical provides (tokens.placement == TabBarPlacement.START || tokens.placement == TabBarPlacement.END)) {
        Box(
            Modifier.align(alignment)
                .offset(tokens.offsetXDp.dp, tokens.offsetYDp.dp)
                .then(width).then(height)
                .clip(RoundedCornerShape(tokens.cornerRadiusDp.dp))
                // ARGB tokens are 32-bit Android colors. Color(ULong) expects Compose's
                // packed color-space representation and can crash with an invalid space index.
                .background(Color(tokens.backgroundArgb.toInt()).copy(alpha = tokens.backgroundOpacity))
                .border(tokens.borderWidthDp.dp, Color(tokens.borderArgb.toInt()), RoundedCornerShape(tokens.cornerRadiusDp.dp)),
            content = content,
        )
        }
    }
}

/**
 * Draws a menu surface over the caller's existing scene. For BLURRED_PREVIEW the
 * caller supplies a true backdrop renderer that captures/processes the pixels behind
 * this surface. No Modifier.blur() is applied to the menu itself.
 */
@Composable
fun EngineMenuPresentationSurface(
    tokens: MenuPresentationTokens,
    modifier: Modifier = Modifier,
    backdropPreview: (@Composable (radiusDp: Float) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolved = tokens.resolve(hasBackdropRenderer = supportsBackdropBlur(Build.VERSION.SDK_INT, backdropPreview != null))
    BoxWithConstraints(modifier) {
        val alignment = when (tokens.placement) {
            MenuPlacement.FIXED -> Alignment.TopEnd
            MenuPlacement.FLOATING -> Alignment.CenterEnd
        }
        Box(
            Modifier.align(alignment)
                .offset(tokens.offsetXDp.dp, tokens.offsetYDp.dp)
                .width(tokens.widthDp.dp)
                .then(if (tokens.heightDp > 0f) Modifier.height(tokens.heightDp.dp) else Modifier)
                .clip(RoundedCornerShape(tokens.cornerRadiusDp.dp)),
        ) {
            if (resolved.effectiveBackdropMode == MenuBackdropMode.BLURRED_PREVIEW ||
                (resolved.effectiveBackdropMode == MenuBackdropMode.IMAGE_VISIBLE && backdropPreview != null)
            ) {
                backdropPreview?.invoke(resolved.effectiveBlurRadiusDp)
            }
            Box(
                Modifier
                    .background(Color(tokens.surfaceArgb.toInt()).copy(alpha = resolved.effectiveOpacity))
                    .border(tokens.borderWidthDp.dp, Color(tokens.borderArgb.toInt()), RoundedCornerShape(tokens.cornerRadiusDp.dp)),
                content = content,
            )
        }
    }
}


/**
 * Renders a caller-provided image/scene preview behind a menu. Blur is applied
 * to this preview layer only; menu text and controls remain sharp. Android 12+
 * is required for the platform blur effect, otherwise menu resolution falls back.
 */
@Composable
fun EngineBlurredBackdropPreview(
    radiusDp: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    require(radiusDp.isFinite() && radiusDp >= 0f) { "Backdrop blur radius must be finite and non-negative." }
    Box(
        modifier = modifier.fillMaxSize().then(if (radiusDp > 0f) Modifier.blur(radiusDp.dp) else Modifier),
        content = content,
    )
}

internal fun supportsBackdropBlur(sdkInt: Int, hasPreviewRenderer: Boolean): Boolean =
    sdkInt >= Build.VERSION_CODES.S && hasPreviewRenderer
