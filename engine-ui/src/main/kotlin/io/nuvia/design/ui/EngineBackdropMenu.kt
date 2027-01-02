package io.nuvia.design.ui

import android.os.Build
import android.view.WindowManager
import android.view.View
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import io.nuvia.design.core.MenuBackdropMode
import io.nuvia.design.core.MenuPlacement
import io.nuvia.design.core.MenuPresentationTokens
import io.nuvia.design.core.resolve

/**
 * A real Android window-backed menu. On Android 12+ the platform blurs the actual
 * window content behind this dialog (FLAG_BLUR_BEHIND + Window.backgroundBlurRadius).
 * This is not Modifier.blur(): menu text and controls remain sharp.
 *
 * When the device/API/window cannot provide backdrop blur, BLURRED_PREVIEW resolves
 * to an opaque menu surface. The saved token choice is not mutated.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EngineBackdropMenuDialog(
    visible: Boolean,
    tokens: MenuPresentationTokens,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dimAmount: Float = 0.18f,
    backdropBlurSupportedOverride: Boolean? = null,
    /** Accessibility pane title announced for the menu window. */
    paneTitle: String? = null,
    /** Focus returns here when the menu closes, when the host provides one. */
    restoreFocusRequester: FocusRequester? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    // Restore only on close, never when the host swaps the requester
    // instance while the menu is open.
    val latestRestoreRequester by rememberUpdatedState(restoreFocusRequester)
    DisposableEffect(visible) {
        onDispose {
            if (visible) latestRestoreRequester?.let { runCatching { it.requestFocus() } }
        }
    }
    if (!visible) return
    require(dimAmount.isFinite() && dimAmount in 0f..1f)
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // Resolve the dialog's own Compose view, not the Activity view from the
        // surrounding composition. The dialog owns a separate Android Window.
        val view = LocalView.current
        val density = LocalDensity.current
        // Walk the complete View parent chain: DialogWindowProvider is not
        // guaranteed to be the immediate parent of LocalView in every host tree.
        var dialogParent: View? = view
        while (dialogParent != null && dialogParent !is DialogWindowProvider) {
            dialogParent = dialogParent.parent as? View
        }
        val window = (dialogParent as? DialogWindowProvider)?.window
        // Hardware acceleration alone is not sufficient: Android can disable
        // cross-window blur globally (common on emulators and low-end devices).
        val crossWindowBlurEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                view.context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true
            }.getOrDefault(false)
        } else {
            false
        }
        val blurSupported = backdropBlurSupportedOverride ?: (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                window != null &&
                view.isHardwareAccelerated &&
                crossWindowBlurEnabled
            )
        val resolved = tokens.resolve(hasBackdropRenderer = blurSupported)
        SideEffect {
            Log.i("NuviaDesignBackdrop", "backdrop_resolution requested=${tokens.backdropMode};effective=${resolved.effectiveBackdropMode};radius_dp=${resolved.effectiveBlurRadiusDp};sdk=${Build.VERSION.SDK_INT};hardware_accelerated=${view.isHardwareAccelerated};window_available=${window != null};cross_window_blur_enabled=$crossWindowBlurEnabled;override=${backdropBlurSupportedOverride ?: "auto"}")
            if (window != null) {
                window.setBackgroundDrawableResource(android.R.color.transparent)
                window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (resolved.effectiveBackdropMode == MenuBackdropMode.BLURRED_PREVIEW) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        window.setBackgroundBlurRadius(with(density) { resolved.effectiveBlurRadiusDp.dp.roundToPx() })
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        window.setBackgroundBlurRadius(0)
                    }
                }
                window.setDimAmount(dimAmount)
            }
        }
        DisposableEffect(window) {
            onDispose {
                if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.setBackgroundBlurRadius(0)
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val alignment = when (tokens.placement) {
                MenuPlacement.FIXED -> Alignment.TopEnd
                MenuPlacement.FLOATING -> Alignment.CenterEnd
            }
            val menuFocusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                // Initial focus goes to the first focusable menu item.
                runCatching { menuFocusRequester.requestFocus() }
            }
            Box(
                modifier = modifier
                    .align(alignment)
                    // D-pad focus search must never leave the menu window.
                    .focusProperties { exit = { FocusRequester.Cancel } }
                    .focusRequester(menuFocusRequester)
                    .focusGroup()
                    .then(
                        if (paneTitle != null) {
                            Modifier.semantics { this.paneTitle = paneTitle }
                        } else {
                            Modifier
                        },
                    )
                    .verticalScroll(rememberScrollState())
                    .offset(tokens.offsetXDp.dp, tokens.offsetYDp.dp)
                    .width(tokens.widthDp.dp)
                    .then(if (tokens.heightDp > 0f) Modifier.height(tokens.heightDp.dp) else Modifier)
                    .clip(RoundedCornerShape(tokens.cornerRadiusDp.dp))
                    .background(
                        Color(tokens.surfaceArgb.toInt()).copy(alpha = resolved.effectiveOpacity),
                    )
                    .border(
                        tokens.borderWidthDp.dp,
                        Color(tokens.borderArgb.toInt()),
                        RoundedCornerShape(tokens.cornerRadiusDp.dp),
                    ),
                content = content,
            )
        }
    }
}

/**
 * Text for custom menu content. Supply the actual final opaque colour behind the
 * text (after surface/backdrop composition); the core resolver preserves the
 * requested colour where possible and otherwise adjusts it to WCAG AA 4.5:1.
 */
@Composable
fun EngineMenuContrastText(
    text: String,
    finalOpaqueBackgroundArgb: Long,
    requestedTextArgb: Long,
    modifier: Modifier = Modifier,
    fontSizeSp: Float = 16f,
    fontWeight: Int = 400,
) {
    val resolved = io.nuvia.design.core.resolveAccessibleTextColor(
        requestedTextArgb,
        finalOpaqueBackgroundArgb,
        4.5f,
    )
    androidx.compose.material3.Text(
        text = text,
        modifier = modifier,
        color = Color(resolved.toInt()),
        fontSize = fontSizeSp.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight(fontWeight),
    )
}
