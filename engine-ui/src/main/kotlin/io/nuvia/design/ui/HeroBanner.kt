package io.nuvia.design.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.nuvia.design.core.HeroAction
import io.nuvia.design.core.HeroContentState
import io.nuvia.design.core.HeroItem
import io.nuvia.design.core.HeroMotionTokens
import io.nuvia.design.core.HeroColorTokens
import io.nuvia.design.core.HeroScrollPolicy
import kotlinx.coroutines.delay

/** Reusable full-bleed Hero driven by a complete content state (NUV-PIS-004).
 * Artwork decoding/loading remains owned by the client adapter. */
@Composable
fun HeroBannerState(
    state: HeroContentState,
    modifier: Modifier = Modifier,
    colors: HeroColorTokens = HeroColorTokens(),
    motionTokens: HeroMotionTokens = HeroMotionTokens(),
    scrollProgress: Float = 0f,
    fadeDistancePx: Float = 1f,
    onAction: (HeroItem, HeroAction) -> Unit = { _, _ -> },
    onArtworkChanged: (HeroItem) -> Unit = {},
    artworkContent: @Composable (io.nuvia.design.core.HeroArtwork, Modifier) -> Unit,
) {
    val items = when (state) {
        is HeroContentState.Ready -> state.items
        is HeroContentState.PartiallyReady -> state.items
        else -> emptyList()
    }
    val initialIndex = when (state) {
        is HeroContentState.Ready -> state.selectedIndex
        is HeroContentState.PartiallyReady -> state.selectedIndex
        else -> 0
    }
    val itemIdentity = remember(items) { items.map { it.id } }
    var displayedIndex by remember(itemIdentity) {
        mutableIntStateOf(initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }
    val latestArtworkChanged by rememberUpdatedState(onArtworkChanged)
    // Profile reduced motion wins over motion tokens; focus inside pauses
    // rotation so a focused action is never removed (D5/D6).
    val renderProfile = EnginePremium.renderProfile()
    val reduceMotion = motionTokens.reduceMotion || renderProfile.reduceMotion ||
        renderProfile.profile == io.nuvia.design.core.EngineRenderProfile.REDUCED
    var hasFocus by remember(itemIdentity) { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var lifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> lifecycleStarted = true
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> lifecycleStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(itemIdentity, motionTokens, lifecycleStarted, reduceMotion, hasFocus) {
        if (lifecycleStarted && !reduceMotion && !hasFocus && items.size > 1) {
            while (true) {
                delay(motionTokens.rotationIntervalMs)
                val nextIndex = nextHeroArtworkIndex(displayedIndex, items.size)
                displayedIndex = nextIndex
                latestArtworkChanged(items[nextIndex])
            }
        }
    }

    Box(
        modifier = modifier.clip(RoundedCornerShape(22.dp))
            .onFocusChanged { hasFocus = it.hasFocus }
            .graphicsLayer { alpha = heroBannerAlpha(scrollProgress, fadeDistancePx) }
            .background(Color(colors.containerArgb)),
    ) {
        if (items.isEmpty()) {
            val strings = LocalEngineStrings.current
            val message = when (state) {
                HeroContentState.Loading -> strings.heroLoading
                HeroContentState.Empty -> strings.heroEmpty
                HeroContentState.Offline -> strings.heroOffline
                HeroContentState.Cancelled -> strings.heroCancelled
                is HeroContentState.Failed -> strings.heroFailed
                else -> strings.heroEmpty
            }
            Text(message, Modifier.align(Alignment.Center).padding(24.dp), color = Color(colors.contentArgb), fontSize = 20.sp)
        } else {
            val safeIndex = displayedIndex.coerceIn(items.indices)
            val item = items[safeIndex]
            Crossfade(
                targetState = item.artwork,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 1 else
                        motionTokens.crossfadeDurationMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                ),
                label = "hero-artwork-crossfade",
            ) { artwork -> artworkContent(artwork, Modifier.fillMaxSize()) }
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(colors.scrimArgb).copy(alpha = 0.05f),
                    0.38f to Color(colors.scrimArgb).copy(alpha = 0.16f),
                    1f to Color(colors.scrimArgb).copy(alpha = 0.88f),
                )
            ))
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.metadata.badges.isNotEmpty()) {
                    Text(item.metadata.badges.joinToString("  •  "), color = Color(colors.accentArgb),
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Text(item.title, color = Color(colors.contentArgb), fontSize = 28.sp, lineHeight = 32.sp,
                    fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                item.metadata.subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color(colors.contentArgb).copy(alpha = 0.88f), fontSize = 13.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1)
                }
                item.metadata.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color(colors.contentArgb).copy(alpha = 0.82f), fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    item.actions.filter { it.enabled }.forEach { action ->
                        var focused by remember(item.id, action.id) { mutableStateOf(false) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .background(if (focused) Color(colors.accentArgb) else Color(colors.contentArgb).copy(alpha = 0.14f))
                                .border(2.dp, if (focused) Color(colors.contentArgb) else Color(colors.contentArgb).copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                                .onFocusChanged { focused = it.isFocused }
                                .clickable { onAction(item, action) }
                                .focusable()
                                .heightIn(min = 48.dp)
                                .semantics(mergeDescendants = true) {
                                    role = Role.Button
                                    contentDescription = action.label
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(action.label, color = if (focused) Color(colors.onAccentArgb) else Color(colors.contentArgb),
                                fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(
                        Modifier.weight(1f).padding(start = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(items.size) { index ->
                            Box(
                                Modifier.padding(horizontal = 3.dp)
                                    .width(if (index == safeIndex) 18.dp else 6.dp)
                                    .background(
                                        if (index == safeIndex) Color(colors.accentArgb) else Color(colors.contentArgb).copy(alpha = 0.55f),
                                        RoundedCornerShape(8.dp),
                                    )
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
                if (state is HeroContentState.PartiallyReady) {
                    Text("${state.remainingSourceCount} source(s) encore en cours",
                        color = Color(colors.contentArgb).copy(alpha = 0.7f), fontSize = 11.sp)
                }
            }
        }
    }
}

internal fun heroBannerAlpha(scrollProgress: Float, fadeDistancePx: Float): Float =
    HeroScrollPolicy.alpha(scrollProgress, fadeDistancePx)

internal fun nextHeroArtworkIndex(currentIndex: Int, itemCount: Int): Int {
    if (itemCount <= 0) return 0
    return (currentIndex + 1).mod(itemCount)
}

/**
 * Compatibility facade for [HeroBannerState]. Kept one transition version
 * with a WARNING deprecation; new code must use [HeroBannerState] for the
 * state-driven hero and [HeroBannerGallery] for the collection hero.
 */
@Deprecated(
    message = "Use HeroBannerState (state) or HeroBannerGallery (collection).",
    replaceWith = ReplaceWith("HeroBannerState(state, modifier, HeroColorTokens(), motionTokens, scrollProgress, fadeDistancePx, onAction, onArtworkChanged, artworkContent)"),
    level = DeprecationLevel.WARNING,
)
@Composable
fun HeroBanner(
    state: HeroContentState,
    modifier: Modifier = Modifier,
    motionTokens: HeroMotionTokens = HeroMotionTokens(),
    scrollProgress: Float = 0f,
    fadeDistancePx: Float = 1f,
    onAction: (HeroItem, HeroAction) -> Unit = { _, _ -> },
    onArtworkChanged: (HeroItem) -> Unit = {},
    artworkContent: @Composable (io.nuvia.design.core.HeroArtwork, Modifier) -> Unit,
) = HeroBannerState(
    state = state,
    modifier = modifier,
    motionTokens = motionTokens,
    scrollProgress = scrollProgress,
    fadeDistancePx = fadeDistancePx,
    onAction = onAction,
    onArtworkChanged = onArtworkChanged,
    artworkContent = artworkContent,
)
