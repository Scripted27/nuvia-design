package io.nuvia.design.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.nuvia.design.core.EngineFocusTokens
import io.nuvia.design.core.ThemeAppearanceTokens

/**
 * TV component foundation (NUV-PIS-002).
 *
 * Every interactive component is D-pad reachable: focus is visible
 * (scale + border from [EngineFocusTokens]), Enter/DPadCenter activates,
 * touch click remains available, and each component exposes a content
 * description and role for accessibility services. The host owns content
 * and business decisions; these components own presentation only.
 */

@Composable
private fun Modifier.engineFocusVisual(
    focused: Boolean,
    enabled: Boolean,
    tokens: EngineFocusTokens,
): Modifier {
    val scale by animateFloatAsState(
        targetValue = tokens.scaleFor(focused, enabled),
        animationSpec = tween(durationMillis = tokens.animationDurationMs),
        label = "engineFocusScale",
    )
    val shape = RoundedCornerShape(tokens.cornerRadiusDp.dp)
    return this
        .graphicsLayer(scaleX = scale, scaleY = scale)
        .clip(shape)
        .border(
            width = if (focused && enabled) tokens.borderWidthDp.dp else 0.dp,
            color = if (focused && enabled) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = shape,
        )
}

@Composable
private fun rememberInitialFocus(
    tokens: EngineFocusTokens,
    enabled: Boolean = true,
): FocusRequester {
    val requester = remember { FocusRequester() }
    // Re-run when the component becomes enabled: a frame/button mounted
    // disabled (loading screen) must still receive its initial focus once
    // it becomes interactive, instead of losing it forever (NUV-PIS-008).
    LaunchedEffect(tokens.requestInitialFocus, enabled) {
        if (tokens.requestInitialFocus && enabled) {
            runCatching { requester.requestFocus() }
        }
    }
    return requester
}

private fun Modifier.engineActivateKeys(enabled: Boolean, onActivate: () -> Unit): Modifier =
    onKeyEvent { event ->
        if (enabled && event.type == KeyEventType.KeyUp &&
            (event.key == Key.Enter || event.key == Key.DirectionCenter)
        ) {
            onActivate()
            true
        } else {
            false
        }
    }

@Composable
fun EngineBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .semantics { contentDescription = text },
    ) {
        Text(text = text, color = contentColor, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun EngineButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    focusTokens: EngineFocusTokens = EngineFocusTokens(),
) {
    var focused by remember { mutableStateOf(false) }
    val requester = rememberInitialFocus(focusTokens, enabled)
    val container = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        selected -> MaterialTheme.colorScheme.primaryContainer
        focused -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = modifier
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .engineActivateKeys(enabled, onClick)
            .clickable(enabled = enabled, onClick = onClick)
            .focusable(enabled = enabled)
            .engineFocusVisual(focused, enabled, focusTokens)
            .background(container)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .semantics {
                contentDescription = label
                role = Role.Button
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            // Disabled text keeps AA contrast (alpha 0.5 measured 3.36:1).
            color = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (focused || selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
fun EngineCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    width: Dp = 220.dp,
    artworkHeight: Dp = 124.dp,
    focusTokens: EngineFocusTokens = EngineFocusTokens(),
    artwork: @Composable BoxScope.() -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    val requester = rememberInitialFocus(focusTokens, enabled)
    Column(
        modifier = modifier
            .width(width)
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused }
            .engineActivateKeys(enabled, onClick)
            .clickable(enabled = enabled, onClick = onClick)
            .focusable(enabled = enabled)
            .engineFocusVisual(focused, enabled, focusTokens)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .semantics {
                contentDescription = listOfNotNull(title, subtitle, badge).joinToString(", ")
                role = Role.Button
                this.selected = selected
            },
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(artworkHeight)) {
            artwork()
            if (badge != null) {
                EngineBadge(
                    text = badge,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun EngineRow(
    modifier: Modifier = Modifier,
    title: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp),
    itemSpacing: Dp = 16.dp,
    content: LazyListScope.() -> Unit,
) {
    Column(modifier = modifier) {
        if (title != null) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 24.dp, bottom = 12.dp)
                    .semantics { heading() },
            )
        }
        LazyRow(
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
            content = content,
        )
    }
}

@Composable
fun EngineGrid(
    columns: Int,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    itemSpacing: Dp = 16.dp,
    content: LazyGridScope.() -> Unit,
) {
    require(columns > 0) { "Grid columns must be positive." }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
        content = content,
    )
}

enum class EngineContentStateKind { LOADING, EMPTY, ERROR, UNAVAILABLE }

@Composable
private fun EngineStateScaffold(
    kind: EngineContentStateKind,
    title: String,
    message: String?,
    modifier: Modifier,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp)
            // Announced when it appears/changes; children keep their own
            // semantics instead of a duplicated merged description.
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (kind == EngineContentStateKind.LOADING &&
            !EnginePremium.renderProfile().reduceMotion
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        Text(
            text = resolvedTitle,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        if (message != null) {
            Text(text = message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionLabel != null && onAction != null) {
            EngineButton(label = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun EngineLoadingState(
    title: String? = null,
    message: String? = null,
    modifier: Modifier = Modifier,
) = EngineStateScaffold(
    EngineContentStateKind.LOADING, title ?: LocalEngineStrings.current.loading,
    message, modifier, null, null,
)

@Composable
fun EngineEmptyState(
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) = EngineStateScaffold(EngineContentStateKind.EMPTY, title, message, modifier, actionLabel, onAction)

@Composable
fun EngineErrorState(
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
) = EngineStateScaffold(
    EngineContentStateKind.ERROR, title, message, modifier,
    retryLabel ?: LocalEngineStrings.current.retry, onRetry,
)

@Composable
fun EngineUnavailableState(
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
) = EngineStateScaffold(EngineContentStateKind.UNAVAILABLE, title, message, modifier, null, null)

@Composable
fun EngineSliderSetting(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    valueLabel: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, color = MaterialTheme.colorScheme.onSurface)
            if (valueLabel != null) {
                Text(text = valueLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Material Slider is D-pad focusable; Left/Right adjust the value.
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.semantics {
                contentDescription = label
                if (valueLabel != null) stateDescription = valueLabel
            },
        )
    }
}

@Composable
fun EngineSwitchSetting(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch) {
                onCheckedChange(it)
            }
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .semantics {
                contentDescription = listOfNotNull(label, description).joinToString(", ")
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = MaterialTheme.colorScheme.onSurface)
            if (description != null) {
                Text(
                    text = description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        // Visual only: the row is the single D-pad focus stop.
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun <T> EngineSelectionSetting(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusTokens: EngineFocusTokens = EngineFocusTokens(),
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(
            text = label, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(8.dp))
        // Options stay reachable when they overflow the viewport width.
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            options.forEach { option ->
                EngineButton(
                    label = optionLabel(option),
                    onClick = { onSelect(option) },
                    enabled = enabled,
                    selected = option == selected,
                    focusTokens = focusTokens,
                )
            }
        }
    }
}

/**
 * Live theme preview surface. It renders the caller's appearance values on a
 * neutral panel; it does not claim backdrop blur. The host decides when the
 * previewed values are persisted or applied to the whole interface.
 */
@Composable
fun EngineThemePreview(
    appearance: ThemeAppearanceTokens,
    modifier: Modifier = Modifier,
    title: String? = null,
    sampleText: String? = null,
) {
    val strings = LocalEngineStrings.current
    val resolvedTitle = title ?: strings.themePreviewTitle
    val resolvedSample = sampleText ?: strings.themePreviewSample
    val surface = MaterialTheme.colorScheme.surface.copy(alpha = appearance.materialOpacity)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
            .padding(20.dp)
            .semantics { contentDescription = resolvedTitle },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = resolvedTitle,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        EngineText(text = resolvedSample, appearance = appearance)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EngineBadge(text = "Flou ${appearance.blurRadiusDp.toInt()} dp")
            EngineBadge(text = "Opacité ${(appearance.materialOpacity * 100).toInt()} %")
        }
    }
}
