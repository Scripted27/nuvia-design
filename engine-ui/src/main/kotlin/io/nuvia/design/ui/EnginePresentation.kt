package io.nuvia.design.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = if (tokens.widthDp > 0f) Modifier.widthIn(max = tokens.widthDp.dp) else Modifier
        val height = if (tokens.heightDp > 0f) Modifier.heightIn(max = tokens.heightDp.dp) else Modifier
        val alignment = when (tokens.placement) {
            TabBarPlacement.TOP -> Alignment.TopCenter
            TabBarPlacement.BOTTOM -> Alignment.BottomCenter
            TabBarPlacement.START -> Alignment.CenterStart
            TabBarPlacement.END -> Alignment.CenterEnd
            TabBarPlacement.FLOATING -> Alignment.TopEnd
        }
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
    val resolved = tokens.resolve(hasBackdropRenderer = backdropPreview != null)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val alignment = when (tokens.placement) {
            MenuPlacement.FIXED -> Alignment.TopEnd
            MenuPlacement.FLOATING -> Alignment.CenterEnd
        }
        Box(
            Modifier.align(alignment)
                .offset(tokens.offsetXDp.dp, tokens.offsetYDp.dp)
                .widthIn(max = tokens.widthDp.dp)
                .then(if (tokens.heightDp > 0f) Modifier.heightIn(max = tokens.heightDp.dp) else Modifier)
                .clip(RoundedCornerShape(tokens.cornerRadiusDp.dp)),
        ) {
            if (resolved.effectiveBackdropMode == MenuBackdropMode.BLURRED_PREVIEW) {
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
