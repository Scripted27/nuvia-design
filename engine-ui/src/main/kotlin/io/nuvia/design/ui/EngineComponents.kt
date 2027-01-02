package io.nuvia.design.ui

import android.graphics.Typeface

import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import io.nuvia.design.core.HeroAction
import io.nuvia.design.core.HeroItem
import io.nuvia.design.core.HeroScrollPolicy
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import io.nuvia.design.core.ColorPaletteTokens
import io.nuvia.design.core.FontFamilyCatalog
import io.nuvia.design.core.TypographyCustomizationTokens
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.VisualTokens
import io.nuvia.design.core.TabFocusPolicy
import io.nuvia.design.core.TabNavigationEntry
import io.nuvia.design.core.TabNavigationEvent
import io.nuvia.design.core.TabNavigationState
import io.nuvia.design.core.ThemeMode
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.HeroColorTokens
import io.nuvia.design.core.ThemeAppearanceTokens
import io.nuvia.design.core.applyToColor
import io.nuvia.design.core.reduceTabNavigation

/**
 * Host-supplied user-visible strings for engine defaults. The engine ships
 * French defaults (its current product language); a host localising its
 * interface passes its own values through [EngineTheme] instead of the
 * engine hard-coding one language. Explicit per-component labels always win.
 */
data class EngineStrings(
    val loading: String = "Chargement…",
    val retry: String = "Réessayer",
    val themePreviewTitle: String = "Aperçu du thème",
    val themePreviewSample: String = "Texte d'exemple",
    val heroLoading: String = "Chargement de la sélection…",
    val heroEmpty: String = "Aucun contenu à la une",
    val heroOffline: String = "Contenu indisponible hors ligne",
    val heroCancelled: String = "Chargement interrompu",
    val heroFailed: String = "Sélection momentanément indisponible",
    val mediaLoading: String = "Chargement du média",
    val mediaIdle: String = "Aucun média",
    val mediaError: String = "Média momentanément indisponible",
    val mediaUnavailable: String = "Média indisponible sur cet appareil",
)

internal val LocalEngineStrings = staticCompositionLocalOf { EngineStrings() }

private val LocalEngineTypographyCustomization = staticCompositionLocalOf { TypographyCustomizationTokens() }
private val LocalEngineAppearance = staticCompositionLocalOf { ThemeAppearanceTokens() }
internal val LocalEngineTabVertical = staticCompositionLocalOf { false }

/** Shared Compose theme adapter for Android mobile and Android TV. */
@Composable
fun EngineTheme(
    tokens: DesignTokens,
    visualTokens: VisualTokens = VisualTokens(),
    colorScheme: ColorScheme? = null,
    appearance: ThemeAppearanceTokens = ThemeAppearanceTokens(),
    typographyCustomization: TypographyCustomizationTokens = TypographyCustomizationTokens(),
    renderProfile: EngineRenderProfileTokens = EngineRenderProfileTokens(),
    strings: EngineStrings = EngineStrings(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (tokens.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val palette = visualTokens.colorsFor(tokens.themeMode, systemDark).withAppearance(appearance)
    val fontOption = FontFamilyCatalog.find(typographyCustomization.fontFamilyId)
        ?: error("Unknown engine font family: ${typographyCustomization.fontFamilyId}")
    val fontFamily = remember(typographyCustomization.fontFamilyId) {
        FontFamily(Typeface.create(fontOption.platformFamilyName, Typeface.NORMAL))
    }
    // Resolve the render tier here, once: a REDUCED profile must actually
    // reach descendants as reduced motion / no blur, not as the raw caller
    // tokens (D7). Capabilities come from this device.
    val resolvedRenderProfile = renderProfile.resolve(rememberEngineRenderCapabilities())
    val resolvedScheme = colorScheme ?: palette.toComposeColorScheme(darkTheme)
    val finalSurface = resolvedScheme.surface.compositeOver(resolvedScheme.background).compositeOver(Color.Black)
    val finalSurfaceArgb = finalSurface.toArgb().toLong() and 0xFFFFFFFFL
    CompositionLocalProvider(
        LocalEngineTypographyCustomization provides typographyCustomization,
        LocalEngineAppearance provides appearance,
        LocalEngineRenderProfile provides resolvedRenderProfile,
        LocalEngineStrings provides strings,
    ) {
        MaterialTheme(
            colorScheme = resolvedScheme,
            typography = visualTokens.typography.toComposeTypography(
                customization = typographyCustomization,
                finalBackgroundArgb = finalSurfaceArgb,
                appearance = appearance,
                fontFamily = fontFamily,
            ),
            content = content,
        )
    }
}

/**
 * Text component that resolves the user's chosen colour against its actual
 * opaque/composited background before drawing. Use this for text on custom
 * surfaces; MaterialTheme typography applies the same rule to the theme surface.
 */
@Composable
fun EngineText(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    backgroundBehindColor: Color = MaterialTheme.colorScheme.background,
    typographyCustomization: TypographyCustomizationTokens? = null,
    appearance: ThemeAppearanceTokens? = null,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val typography = typographyCustomization ?: LocalEngineTypographyCustomization.current
    val effects = appearance ?: LocalEngineAppearance.current
    val finalBackground = backgroundColor.compositeOver(backgroundBehindColor).compositeOver(Color.Black)
    val backgroundArgb = finalBackground.toArgb().toLong() and 0xFFFFFFFFL
    val foregroundArgb = typography.resolveTextColor(backgroundArgb, effects)
    val option = FontFamilyCatalog.find(typography.fontFamilyId)
        ?: error("Unknown engine font family: ${typography.fontFamilyId}")
    val family = remember(typography.fontFamilyId) {
        FontFamily(Typeface.create(option.platformFamilyName, Typeface.NORMAL))
    }
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(
            color = Color(foregroundArgb.toInt()),
            fontFamily = family,
            fontWeight = FontWeight(typography.fontWeight),
            fontSize = typography.fontSizeSp.sp,
            lineHeight = (typography.fontSizeSp * typography.lineHeightMultiplier).sp,
        ),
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
    selectedTabFocusRequester: FocusRequester? = null,
    onTabFocus: (String) -> Unit = {},
) {
    val vertical = LocalEngineTabVertical.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val requesters = remember(tabs) { tabs.map { FocusRequester() } }
    // Effective requester per tab: the selected tab may be attached to the
    // host requester instead of its internal one. Navigation must target
    // the attached requester or D-pad movement into the selected tab is
    // consumed without moving (D1).
    fun effectiveRequester(index: Int): FocusRequester =
        if (navigation.selectedTabId == tabs[index].id && selectedTabFocusRequester != null) {
            selectedTabFocusRequester
        } else {
            requesters[index]
        }
    val navigationTabs = remember(tabs) { tabs.map { TabNavigationEntry(it.id, it.enabled) } }
    val enterDownTabs = remember(tabs) { BooleanArray(tabs.size) }
    LaunchedEffect(requestInitialFocus, requesters, selectedTabFocusRequester) { // initial focus only
        if (requestInitialFocus) {
            val selectedIndex = tabs.indexOfFirst { it.id == navigation.selectedTabId }
            val initialRequester = when {
                selectedIndex >= 0 -> effectiveRequester(selectedIndex)
                else -> requesters.firstOrNull()
            }
            // The focus target can be attached one or more frames after the
            // composable enters a newly resumed/recreated Activity window.
            // Retry briefly instead of making a one-shot request too early.
            for (attempt in 0 until 30) {
                withFrameNanos { }
                val accepted = runCatching {
                    initialRequester?.requestFocus() == true
                }.getOrDefault(false)
                if (accepted) break
            }
        }
    }

    Layout(
        modifier = modifier.focusGroup(),
        content = {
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
                        .focusRequester(effectiveRequester(index))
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
                            // Horizontal order follows layout direction: in
                            // RTL, Left moves to the next tab.
                            val forwardKey = when {
                                vertical -> Key.DirectionDown
                                rtl -> Key.DirectionLeft
                                else -> Key.DirectionRight
                            }
                            val backwardKey = when {
                                vertical -> Key.DirectionUp
                                rtl -> Key.DirectionRight
                                else -> Key.DirectionLeft
                            }
                            when {
                                event.type == KeyEventType.KeyDown && event.key == forwardKey -> {
                                    val nextIndex = (index + 1 until tabs.size).firstOrNull { tabs[it].enabled }
                                    if (nextIndex != null) effectiveRequester(nextIndex).requestFocus()
                                    nextIndex != null
                                }
                                event.type == KeyEventType.KeyDown && event.key == backwardKey -> {
                                    val previousIndex = (index - 1 downTo 0).firstOrNull { tabs[it].enabled }
                                    if (previousIndex != null) effectiveRequester(previousIndex).requestFocus()
                                    previousIndex != null
                                }
                                // Activation requires the matching KeyDown on
                                // this tab: an orphan KeyUp (press started
                                // elsewhere, focus moved meanwhile) must not
                                // activate the newly focused tab.
                                event.type == KeyEventType.KeyDown &&
                                    (event.key == Key.Enter || event.key == Key.DirectionCenter) -> {
                                    enterDownTabs[index] = true
                                    true
                                }
                                event.type == KeyEventType.KeyUp &&
                                    (event.key == Key.Enter || event.key == Key.DirectionCenter) -> {
                                    val wasDown = enterDownTabs[index]
                                    enterDownTabs[index] = false
                                    if (wasDown) {
                                        val next = reduceTabNavigation(
                                            navigation,
                                            TabNavigationEvent.Activate(tab.id),
                                            policy,
                                            navigationTabs,
                                        )
                                        if (next != navigation) onNavigationChange(next)
                                    }
                                    true
                                }
                                else -> false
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
                        .heightIn(min = 48.dp)
                        .semantics(mergeDescendants = true) {
                            role = androidx.compose.ui.semantics.Role.Tab
                            this.selected = selected
                            contentDescription = tab.label
                        }
                        .clip(shape)
                        .background(container)
                        .border(
                            width = if (focused) visualTokens.components.tabFocusedBorderWidthDp.dp
                            else visualTokens.components.tabBorderWidthDp.dp,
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
        },
    ) { measurables, constraints ->
        val gap = itemSpacing.roundToPx()
        val placeables = if (vertical) {
            measurables.map {
                it.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = constraints.maxHeight))
            }
        } else {
            measurables.map {
                it.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = constraints.maxWidth))
            }
        }
        val contentWidth = if (vertical) placeables.maxOfOrNull { it.width } ?: 0
        else placeables.sumOf { it.width } + gap * (placeables.size - 1).coerceAtLeast(0)
        val contentHeight = if (vertical) placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0)
        else placeables.maxOfOrNull { it.height } ?: 0
        layout(
            width = contentWidth.coerceIn(constraints.minWidth, constraints.maxWidth),
            height = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {
            var cursor = 0
            placeables.forEach { placeable ->
                if (vertical) {
                    placeable.placeRelative(0, cursor)
                    cursor += placeable.height + gap
                } else {
                    placeable.placeRelative(cursor, 0)
                    cursor += placeable.width + gap
                }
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
    shape: Shape = RoundedCornerShape(tokens.menus.cornerRadiusDp.dp),
    visualTokens: VisualTokens = VisualTokens(),
    contentPadding: PaddingValues = PaddingValues(visualTokens.components.panelContentPaddingDp.dp),
    borderWidth: Dp = visualTokens.components.panelBorderWidthDp.dp,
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


/** Applies the engine's continuous appearance controls to every semantic palette color. */
internal fun ColorPaletteTokens.withAppearance(appearance: ThemeAppearanceTokens): ColorPaletteTokens =
    copy(
        background = appearance.applyToColor(background).argb,
        surface = appearance.applyToColor(surface).argb,
        elevatedSurface = appearance.applyToColor(elevatedSurface).argb,
        primary = appearance.applyToColor(primary).argb,
        onPrimary = appearance.applyToColor(onPrimary).argb,
        text = appearance.applyToColor(text).argb,
        secondaryText = appearance.applyToColor(secondaryText).argb,
        outline = appearance.applyToColor(outline).argb,
        focus = appearance.applyToColor(focus).argb,
    )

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
            primaryContainer = colors[6], onPrimaryContainer = colors[5],
            secondaryContainer = colors[6], onSecondaryContainer = colors[5],
            tertiary = colors[9], onTertiary = colors[1],
            background = colors[2], onBackground = colors[3],
            surface = colors[4], onSurface = colors[5],
            surfaceVariant = colors[6], onSurfaceVariant = colors[7],
            outline = colors[8], outlineVariant = colors[8], secondary = colors[9],
        )
    } else {
        lightColorScheme(
            primary = colors[0], onPrimary = colors[1],
            primaryContainer = colors[6], onPrimaryContainer = colors[5],
            secondaryContainer = colors[6], onSecondaryContainer = colors[5],
            tertiary = colors[9], onTertiary = colors[1],
            background = colors[2], onBackground = colors[3],
            surface = colors[4], onSurface = colors[5],
            surfaceVariant = colors[6], onSurfaceVariant = colors[7],
            outline = colors[8], outlineVariant = colors[8], secondary = colors[9],
        )
    }
}

internal fun io.nuvia.design.core.TypographyTokens.toComposeTypography(
    customization: TypographyCustomizationTokens? = null,
    finalBackgroundArgb: Long = 0xFFFFFFFFL,
    appearance: ThemeAppearanceTokens = ThemeAppearanceTokens(),
    fontFamily: FontFamily? = null,
): Typography {
    val family = fontFamily ?: FontFamily.Default
    if (customization == null) {
        // Preserve the base visual-token contract when no user override is supplied.
        // This path is deliberately free of Android Typeface calls for JVM unit tests.
        return Typography(
            bodyLarge = TextStyle(
                fontFamily = family,
                fontSize = bodySizeSp.sp,
                lineHeight = bodyLineHeightSp.sp,
            ),
            bodyMedium = TextStyle(
                fontFamily = family,
                fontSize = bodySizeSp.sp,
                lineHeight = bodyLineHeightSp.sp,
            ),
            bodySmall = TextStyle(
                fontFamily = family,
                fontSize = captionSizeSp.sp,
            ),
            titleLarge = TextStyle(
                fontFamily = family,
                fontSize = titleSizeSp.sp,
                lineHeight = titleLineHeightSp.sp,
            ),
            titleMedium = TextStyle(
                fontFamily = family,
                fontSize = subtitleSizeSp.sp,
            ),
            headlineLarge = TextStyle(
                fontFamily = family,
                fontSize = displaySizeSp.sp,
            ),
        )
    }

    val scale = customization.fontSizeSp / bodySizeSp
    val option = FontFamilyCatalog.find(customization.fontFamilyId)
        ?: error("Unknown engine font family: ${customization.fontFamilyId}")
    val weight = FontWeight(customization.fontWeight)
    val color = Color(customization.resolveTextColor(finalBackgroundArgb, appearance).toInt())
    return Typography(
        bodyLarge = TextStyle(
            color = color, fontFamily = family, fontWeight = weight,
            fontSize = (bodySizeSp * scale).sp,
            lineHeight = (bodySizeSp * customization.lineHeightMultiplier).sp,
        ),
        bodyMedium = TextStyle(
            color = color, fontFamily = family, fontWeight = weight,
            fontSize = (bodySizeSp * scale).sp,
            lineHeight = (bodySizeSp * customization.lineHeightMultiplier).sp,
        ),
        bodySmall = TextStyle(
            color = color, fontFamily = family, fontWeight = weight,
            fontSize = (captionSizeSp * scale).sp,
        ),
        titleLarge = TextStyle(
            color = color, fontFamily = family, fontWeight = weight,
            fontSize = (titleSizeSp * scale).sp,
            lineHeight = (titleSizeSp * customization.lineHeightMultiplier).sp,
        ),
        titleMedium = TextStyle(
            color = color, fontFamily = family, fontWeight = weight,
            fontSize = (subtitleSizeSp * scale).sp,
        ),
        headlineLarge = TextStyle(
            color = color, fontFamily = family, fontWeight = weight,
            fontSize = (displaySizeSp * scale).sp,
        ),
    )
}


/** Generic TV/mobile Hero gallery (collection) with platform-owned image
 * loading (NUV-PIS-004). Height adapts to the available viewport height
 * unless [height] is given explicitly. */
@Composable
fun HeroBannerGallery(
    items: List<HeroItem>,
    artwork: Map<String, Painter>,
    modifier: Modifier = Modifier,
    height: Dp? = null,
    rotationIntervalMillis: Long = 8_000L,
    crossfadeMillis: Int = 700,
    scrollOffsetPx: Float = 0f,
    scrollFadeRangePx: Float = 420f,
    minAlpha: Float = HeroScrollPolicy.MINIMUM_ALPHA,
    isActive: Boolean = true,
    onAction: (HeroAction) -> Unit = {},
    onActionFocusChanged: (HeroAction, Boolean) -> Unit = { _, _ -> },
    colors: HeroColorTokens = HeroColorTokens(),
) {
    validateHeroBannerConfiguration(items.size, rotationIntervalMillis, crossfadeMillis, scrollFadeRangePx, minAlpha)
    var previousIndex by remember(items) { mutableIntStateOf(0) }
    var currentIndex by remember(items) { mutableIntStateOf(0) }
    val crossfade = remember(items) { Animatable(1f) }
    // Reduced motion (profile-resolved by EngineTheme) stops auto-rotation
    // and crossfade; focus inside the gallery pauses rotation so the
    // focused action is never removed under the user (D5/D6).
    val renderProfile = EnginePremium.renderProfile()
    val reduceMotion = renderProfile.reduceMotion ||
        renderProfile.profile == EngineRenderProfile.REDUCED
    var hasFocus by remember(items) { mutableStateOf(false) }

    LaunchedEffect(items, isActive, rotationIntervalMillis, crossfadeMillis, reduceMotion, hasFocus) {
        if (!isActive || items.size < 2 || reduceMotion || hasFocus) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(rotationIntervalMillis)
            previousIndex = currentIndex
            currentIndex = (currentIndex + 1) % items.size
            crossfade.snapTo(0f)
            crossfade.animateTo(1f, animationSpec = tween(crossfadeMillis))
        }
    }

    val alpha = HeroScrollPolicy.alpha(scrollOffsetPx, scrollFadeRangePx)
    val previousItem = items[previousIndex.coerceIn(items.indices)]
    val currentItem = items[currentIndex.coerceIn(items.indices)]
    val previousPainter = artwork[previousItem.artwork.id]
    val currentPainter = artwork[currentItem.artwork.id]

    BoxWithConstraints(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).alpha(alpha)
            .onFocusChanged { hasFocus = it.hasFocus },
    ) {
        val heroHeight = height ?: if (maxHeight == Dp.Infinity) 520.dp else io.nuvia.design.core.adaptiveHeroHeightDp(maxHeight.value).dp
        Box(Modifier.fillMaxWidth().height(heroHeight)) {
        if (previousPainter != null && previousIndex != currentIndex) {
            Image(painter = previousPainter, contentDescription = previousItem.artwork.contentDescription, modifier = Modifier.fillMaxSize().alpha(1f - crossfade.value), contentScale = ContentScale.Crop)
        }
        if (currentPainter != null) {
            Image(painter = currentPainter, contentDescription = currentItem.artwork.contentDescription ?: currentItem.title, modifier = Modifier.fillMaxSize().alpha(crossfade.value), contentScale = ContentScale.Crop)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to Color(colors.scrimArgb).copy(alpha = 0.92f),
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 42.dp, vertical = 34.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(currentItem.title, color = Color(colors.contentArgb), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            val metadata = buildList {
                currentItem.metadata.subtitle?.let(::add)
                currentItem.metadata.description?.let(::add)
                addAll(currentItem.metadata.badges)
            }
            if (metadata.isNotEmpty()) {
                Text(metadata.joinToString("  •  "), color = Color(colors.contentArgb).copy(alpha = 0.86f), style = MaterialTheme.typography.bodyLarge)
            }
            if (currentItem.actions.isNotEmpty()) {
                Row(Modifier.focusGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    currentItem.actions.filter { it.enabled }.forEach { action ->
                        Box(
                            Modifier.clickable { onAction(action) }.focusable()
                                .onFocusChanged { onActionFocusChanged(action, it.isFocused) }
                                .heightIn(min = 48.dp)
                                .semantics(mergeDescendants = true) {
                                    role = androidx.compose.ui.semantics.Role.Button
                                    contentDescription = action.label
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                                .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(action.label, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        }
    }
}

internal fun validateHeroBannerConfiguration(
    itemCount: Int,
    rotationIntervalMillis: Long,
    crossfadeMillis: Int,
    scrollFadeRangePx: Float,
    minAlpha: Float,
) {
    require(itemCount > 0) { "HeroBanner requires at least one item." }
    require(rotationIntervalMillis > 0L) { "Rotation interval must be positive." }
    require(crossfadeMillis >= 0) { "Crossfade duration must not be negative." }
    require(scrollFadeRangePx > 0f) { "Scroll fade range must be positive." }
    require(minAlpha == HeroScrollPolicy.MINIMUM_ALPHA) { "HeroBanner uses the core HeroScrollPolicy minimum alpha." }
}

/**
 * Compatibility facade for [HeroBannerGallery]. Kept one transition version
 * with a WARNING deprecation; new code must use [HeroBannerGallery] for the
 * collection hero and [HeroBannerState] for the state-driven hero.
 */
@Deprecated(
    message = "Use HeroBannerGallery (collection) or HeroBannerState (state).",
    replaceWith = ReplaceWith("HeroBannerGallery(items, artwork, modifier, null, rotationIntervalMillis, crossfadeMillis, scrollOffsetPx, scrollFadeRangePx, minAlpha, isActive, onAction, onActionFocusChanged)"),
    level = DeprecationLevel.WARNING,
)
@Composable
fun HeroBanner(
    items: List<HeroItem>,
    artwork: Map<String, Painter>,
    modifier: Modifier = Modifier,
    rotationIntervalMillis: Long = 8_000L,
    crossfadeMillis: Int = 700,
    scrollOffsetPx: Float = 0f,
    scrollFadeRangePx: Float = 420f,
    minAlpha: Float = HeroScrollPolicy.MINIMUM_ALPHA,
    isActive: Boolean = true,
    onAction: (HeroAction) -> Unit = {},
    onActionFocusChanged: (HeroAction, Boolean) -> Unit = { _, _ -> },
) = HeroBannerGallery(
    items = items,
    artwork = artwork,
    modifier = modifier,
    rotationIntervalMillis = rotationIntervalMillis,
    crossfadeMillis = crossfadeMillis,
    scrollOffsetPx = scrollOffsetPx,
    scrollFadeRangePx = scrollFadeRangePx,
    minAlpha = minAlpha,
    isActive = isActive,
    onAction = onAction,
    onActionFocusChanged = onActionFocusChanged,
)
