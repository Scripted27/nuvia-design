package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TabAvailabilityTest {
    private val tabs = listOf(
        TabNavigationEntry("home"),
        TabNavigationEntry("apps"),
        TabNavigationEntry("library", enabled = false),
    )

    @Test
    fun disabledTabCannotReceiveFocusOrActivation() {
        val initial = TabNavigationState(focusedTabId = "home", selectedTabId = "home")
        assertEquals(
            initial,
            reduceTabNavigation(initial, TabNavigationEvent.Focus("library"), TabFocusPolicy.FOCUS_SELECT, tabs),
        )
        assertEquals(
            initial,
            reduceTabNavigation(initial, TabNavigationEvent.Activate("library"), TabFocusPolicy.FOCUS_SELECT, tabs),
        )
    }

    @Test
    fun removedOrDisabledStateReferencesAreCleared() {
        val stale = TabNavigationState(focusedTabId = "library", selectedTabId = "missing")
        assertEquals(
            TabNavigationState(),
            reduceTabNavigation(stale, TabNavigationEvent.Focus("missing"), TabFocusPolicy.FOCUS_SELECT, tabs),
        )
    }

    @Test
    fun enabledFocusStillUsesConfiguredSelectionPolicy() {
        val initial = TabNavigationState(focusedTabId = "home", selectedTabId = "home")
        assertEquals(
            TabNavigationState(focusedTabId = "apps", selectedTabId = "home"),
            reduceTabNavigation(initial, TabNavigationEvent.Focus("apps"), TabFocusPolicy.HYBRID, tabs),
        )
    }

    @Test
    fun duplicateTabIdsAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            reduceTabNavigation(
                TabNavigationState(),
                TabNavigationEvent.Focus("home"),
                TabFocusPolicy.FOCUS_SELECT,
                listOf(TabNavigationEntry("home"), TabNavigationEntry("home")),
            )
        }
    }
}
