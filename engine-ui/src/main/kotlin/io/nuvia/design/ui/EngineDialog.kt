package io.nuvia.design.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.nuvia.design.core.EngineFocusTokens

/** Which action receives deterministic initial focus inside [EngineDialog]. */
enum class EngineDialogInitialFocus { PRIMARY, SECONDARY }

/**
 * Generic confirmation/information dialog (NUV-PIS-003).
 *
 * Presentation only: title, optional content, primary/secondary actions.
 * It knows nothing about applications, updates or any client domain.
 * Focus is confined by the dialog window, initial focus is configurable,
 * Back (and outside click when [dismissOnClickOutside]) calls [onDismiss],
 * and when the dialog leaves composition focus is returned to
 * [restoreFocusRequester] when the host provides one. Reduced motion is
 * honoured through [focusTokens] (`animationDurationMs = 0`); the dialog
 * itself runs no entrance animation. Colours come from the engine theme.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun EngineDialog(
    title: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    initialFocus: EngineDialogInitialFocus = EngineDialogInitialFocus.PRIMARY,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    focusTokens: EngineFocusTokens = EngineFocusTokens(),
    restoreFocusRequester: FocusRequester? = null,
    content: @Composable () -> Unit = {},
) {
    // Restore only when the dialog actually leaves composition. Keying the
    // effect on the requester restored focus behind the still-open dialog
    // whenever the host supplied a different requester instance.
    val latestRestoreRequester by rememberUpdatedState(restoreFocusRequester)
    DisposableEffect(Unit) {
        onDispose {
            latestRestoreRequester?.let { runCatching { it.requestFocus() } }
        }
    }
    val maxDialogHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false,
        ),
    ) {
        val shape = RoundedCornerShape(focusTokens.cornerRadiusDp.dp)
        Column(
            modifier = modifier
                // D-pad focus search must never leave the dialog window.
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup()
                .widthIn(min = 320.dp, max = 640.dp)
                .heightIn(max = maxDialogHeight)
                .fillMaxWidth(0.9f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, shape)
                .padding(28.dp)
                .semantics { paneTitle = title },
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            // Long content scrolls (D-pad focus brings items into view);
            // title and actions stay reachable.
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                content()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (secondaryLabel != null && onSecondary != null) {
                    EngineButton(
                        label = secondaryLabel,
                        onClick = onSecondary,
                        focusTokens = focusTokens.copy(
                            requestInitialFocus =
                                initialFocus == EngineDialogInitialFocus.SECONDARY,
                        ),
                    )
                }
                EngineButton(
                    label = primaryLabel,
                    onClick = onPrimary,
                    selected = true,
                    focusTokens = focusTokens.copy(
                        requestInitialFocus =
                            initialFocus == EngineDialogInitialFocus.PRIMARY ||
                                secondaryLabel == null || onSecondary == null,
                    ),
                )
            }
        }
    }
}
