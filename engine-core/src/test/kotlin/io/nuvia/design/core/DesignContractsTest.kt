package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DesignContractsTest {
    @Test
    fun defaultTokensMatchPortableDesignBaseline() {
        val tokens = DesignTokens()
        assertEquals(32f, tokens.icons.sizeDp)
        assertEquals(IconShape.CIRCLE, tokens.icons.shape)
        assertEquals(544f, tokens.menus.widthDp)
        assertEquals(720f, tokens.menus.heightDp)
        assertEquals(24f, tokens.menus.cornerRadiusDp)
    }

    @Test
    fun tokensRejectInvalidDimensions() {
        assertFailsWith<IllegalArgumentException> { IconTokens(sizeDp = 0f) }
        assertFailsWith<IllegalArgumentException> { MenuTokens(cornerRadiusDp = 400f) }
    }

    @Test
    fun unsupportedEffectsUseExplicitSolidFallback() {
        val requested = SurfaceEffectSpec(blurRadiusDp = 22f, opacity = 0.88f)
        val resolved = requested.resolve(RenderCapabilities(false, false))

        assertEquals(0f, resolved.blurRadiusDp)
        assertEquals(1f, resolved.opacity)
        assertTrue(resolved.usedFallback)
    }

    @Test
    fun supportedEffectsArePreserved() {
        val requested = SurfaceEffectSpec(blurRadiusDp = 12f, opacity = 0.94f)
        val resolved = requested.resolve(RenderCapabilities(true, true))

        assertEquals(12f, resolved.blurRadiusDp)
        assertEquals(0.94f, resolved.opacity)
        assertFalse(resolved.usedFallback)
    }

    @Test
    fun tvFocusCanSelectWithoutActivation() {
        val next = reduceTabNavigation(
            TabNavigationState(selectedTabId = "home"),
            TabNavigationEvent.Focus("apps"),
            TabFocusPolicy.FOCUS_SELECT,
        )

        assertEquals("apps", next.focusedTabId)
        assertEquals("apps", next.selectedTabId)
    }

    @Test
    fun activateOnlyDoesNotCommitOnFocus() {
        val next = reduceTabNavigation(
            TabNavigationState(selectedTabId = "home"),
            TabNavigationEvent.Focus("apps"),
            TabFocusPolicy.ACTIVATE_ONLY,
        )
        assertEquals("home", next.selectedTabId)
        assertEquals("apps", next.focusedTabId)
    }

    @Test
    fun prefetchIsBoundedAndDirectionAware() {
        val result = planAdjacentPrefetch(
            selectedIndex = 2,
            tabCount = 6,
            direction = NavigationDirection.FORWARD,
            budget = PrefetchBudget(adjacentTabs = 1, maxEntries = 2),
        )
        assertEquals(listOf(3, 1), result)
        assertTrue(result.size <= 2)
    }

    @Test
    fun prefetchHandlesEdgesAndEmptyLists() {
        assertEquals(
            listOf(1),
            planAdjacentPrefetch(0, 3, NavigationDirection.FORWARD, PrefetchBudget()),
        )
        assertEquals(emptyList(), planAdjacentPrefetch(-1, 0, NavigationDirection.FORWARD, PrefetchBudget()))
    }
}
