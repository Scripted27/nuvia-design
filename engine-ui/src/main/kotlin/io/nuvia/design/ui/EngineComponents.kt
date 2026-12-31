package io.nuvia.design.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nuvia.design.core.ColorPaletteTokens
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.VisualTokens
import io.nuvia.design.core.TabFocusPolicy
import io.nuvia.design.core.TabNavigationEntry
import io.nuvia.design.core.TabNavigationEvent
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.core.reduceTabNavigation

/** Shared Compose theme adapter for Android mobile and Android TV. */
@Composable
fun EngineTheme(
    tokens: DesignTokens,
    visualTokens: VisualTokens = VisualTokens(),
    colorScheme: ColorScheme? = null,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (tokens.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val palette = visualTokens.colorsFor(tokens.themeMode, systemDark)
    MaterialTheme(
        colorScheme = colorScheme ?: palette.toComposeColorScheme(darkTheme),
        typography = visualTokens.typography.toComposeTypography(),
        content = content,
    )
}

data class EngineTab(
    val id: String,
    val label: String,
    val enabled: Boolean = true,
) {
    init {
        require(id.isNotBlank()) { "Tab id must not be blank." }
        require(label.isNotBlank()) { "Tab label must not be blank." }
    }
}

data class EngineTabBarColors(
    val container: Color,
    val selectedContainer: Color,
    val focusedContainer: Color,
    val border: Color,
    val focusedBorder: Color,
    val content: Color,
    val selectedContent: Color,
)

object EngineTabBarDefaults {
    /** Resolve defaults from the active theme; callers may still override each role. */
    @Composable
    fun colors(
        container: Color = Color.Transparent,
        selectedContainer: Color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
        focusedContainer: Color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
        border: Color = MaterialTheme.colorScheme.outline,
        focusedBorder: Color = MaterialTheme.colorScheme.secondary,
        content: Color = MaterialTheme.colorScheme.onSurface,
        selectedContent: Color = MaterialTheme.colorScheme.secondary,
    ) = EngineTabBarColors(
        container, selectedContainer, focusedContainer, border,
        focusedBorder, content, selectedContent,
    )
}

/**
 * Shared tab strip. Focus selection is policy-driven by engine-core; touch/click
 * activation is supported by the same component on mobile.
 */
@Composable
fun EngineTabBar(
    tabs: List<EngineTab>,
    navigation: TabNavigationState,
    onNavigationChange: (TabNavigationState) -> Unit,
    policy: TabFocusPolicy = TabFocusPolicy.FOCUS_SELECT,
    modifier: Modifier = Modifier,
    colors: EngineTabBarColors = EngineTabBarDefaults.colors(),
    visualTokens: VisualTokens = VisualTokens(),
    itemSpacing: Dp = visualTokens.components.tabItemSpacingDp.dp,
    shape: Shape = RoundedCornerShape(visualTokens.components.tabCornerRadiusDp.dp),
    horizontalPadding: Dp = visualTokens.components.tabHorizontalPaddingDp.dp,
    verticalPadding: Dp = visualTokens.components.tabVerticalPaddingDp.dp,
    fontSize: TextUnit = visualTokens.typography.bodySizeSp.sp,
    requestInitialFocus: Boolean = false,
    onTabFocus: (String) -> Unit = {},
) {
    val requesters = remember(tabs) { tabs.map { FocusRequester() } }
    val navigationTabs = remember(tabs) { tabs.map { TabNavigationEntry(it.id, it.enabled) } }
    LaunchedEffect(requestInitialFocus, requesters) {
        if (requestInitialFocus) requesters.firstOrNull()?.requestFocus()
    }

    Row(
        modifier = modifier.focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, tab ->
            val focused = navigation.focusedTabId == tab.id
            val selected = navigation.selectedTabId == tab.id
            val container = when {
                selected -> colors.selectedContainer
                focused -> colors.focusedContainer
                else -> colors.container
            }
            Box(
                Modifier
                    .focusRequester(requesters[index])
                    .onFocusChanged { state ->
                        if (state.isFocused && tab.enabled) {
                            val next = reduceTabNavigation(
                                navigation,
                                TabNavigationEvent.Focus(tab.id),
                                policy,
                                navigationTabs,
                            )
                            if (next != navigation) onNavigationChange(next)
                            onTabFocus(tab.id)
                        }
                    }
                    .onKeyEvent { event ->
                        if (
                            event.type == KeyEventType.KeyUp &&
                            (event.key == Key.Enter || event.key == Key.DirectionCenter)
                        ) {
                            val next = reduceTabNavigation(
                                navigation,
                                TabNavigationEvent.Activate(tab.id),
                                policy,
                                navigationTabs,
                            )
                            if (next != navigation) onNavigationChange(next)
                            true
                        } else {
                            false
                        }
                    }
                    .clickable(enabled = tab.enabled) {
                        val next = reduceTabNavigation(
                            navigation,
                            TabNavigationEvent.Activate(tab.id),
                            policy,
                            navigationTabs,
                        )
                        if (next != navigation) onNavigationChange(next)
                    }
                    .focusable(enabled = tab.enabled)
                    .clip(shape)
                    .background(container)
                    .border(
                        width = if (focused) {
                            visualTokens.components.tabFocusedBorderWidthDp.dp
                        } else {
                            visualTokens.components.tabBorderWidthDp.dp
                        },
                        color = if (focused) colors.focusedBorder else colors.border,
                        shape = shape,
                    )
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            ) {
                Text(
                    text = tab.label,
                    color = if (selected) colors.selectedContent else colors.content,
                    fontSize = fontSize,
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

/**
 * Shared token-sized panel. The caller resolves effect capabilities in core and
 * supplies the resulting opacity. Blur remains a platform adapter operation;
 * this composable deliberately does not blur its own text/content as a fake
 * substitute for backdrop blur.
 */
@Composable
fun EnginePanel(
    tokens: DesignTokens,
    opacity: Float = 1f,
    modifier: Modifier = Modifier,
    width: Dp = tokens.menus.widthDp.dp,
    maxHeight: Dp = tokens.menus.heightDp.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    borderWidth: Dp = visualTokens.components.panelBorderWidthDp.dp,
    shape: Shape = RoundedCornerShape(tokens.menus.cornerRadiusDp.dp),
    visualTokens: VisualTokens = VisualTokens(),
    contentPadding: PaddingValues = PaddingValues(visualTokens.components.panelContentPaddingDp.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    require(opacity.isFinite() && opacity in 0f..1f) { "Panel opacity must be within 0..1." }
    Column(
        modifier = modifier
            .width(width)
            .heightIn(max = maxHeight)
            .clip(shape)
            .background(containerColor.copy(alpha = opacity))
            .border(borderWidth, borderColor, shape)
            .padding(contentPadding),
        content = content,
    )
}

internal fun ColorPaletteTokens.toComposeColorScheme(darkTheme: Boolean): ColorScheme {
    val colors = arrayOf(
        Color(primary.toInt()), Color(onPrimary.toInt()),
        Color(background.toInt()), Color(text.toInt()),
        Color(surface.toInt()), Color(text.toInt()),
        Color(elevatedSurface.toInt()), Color(secondaryText.toInt()),
        Color(outline.toInt()), Color(focus.toInt()),
    )
    return if (darkTheme) {
        darkColorScheme(
            primary = colors[0], onPrimary = colors[1],
            background = colors[2], onBackground = colors[3],
            surface = colors[4], onSurface = colors[5],
            surfaceVariant = colors[6], onSurfaceVariant = colors[7],
            outline = colors[8], secondary = colors[9],
        )
    } else {
        lightColorScheme(
            primary = colors[0], onPrimary = colors[1],
            background = colors[2], onBackground = colors[3],
            surface = colors[4], onSurface = colors[5],
            surfaceVariant = colors[6], onSurfaceVariant = colors[7],
            outline = colors[8], secondary = colors[9],
        )
    }
}

internal fun io.nuvia.design.core.TypographyTokens.toComposeTypography(): Typography = Typography(
    bodyLarge = TextStyle(fontSize = bodySizeSp.sp, lineHeight = bodyLineHeightSp.sp),
    bodyMedium = TextStyle(fontSize = bodySizeSp.sp, lineHeight = bodyLineHeightSp.sp),
    bodySmall = TextStyle(fontSize = captionSizeSp.sp),
    titleLarge = TextStyle(fontSize = titleSizeSp.sp, lineHeight = titleLineHeightSp.sp),
    titleMedium = TextStyle(fontSize = subtitleSizeSp.sp),
    headlineLarge = TextStyle(fontSize = displaySizeSp.sp),
)
