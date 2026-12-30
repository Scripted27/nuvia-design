package dev.nuvia.design.core

enum class TabFocusPolicy {
    /** Focus changes the selected tab immediately; OK remains for content actions. */
    FOCUS_SELECT,
    /** Focus is only navigation; OK commits the selected tab. */
    ACTIVATE_ONLY,
    /** Focus previews a tab; OK commits it. */
    HYBRID,
}

data class TabNavigationState(
    val focusedTabId: String? = null,
    val selectedTabId: String? = null,
)

sealed interface TabNavigationEvent {
    data class Focus(val tabId: String) : TabNavigationEvent
    data class Activate(val tabId: String) : TabNavigationEvent
}

fun reduceTabNavigation(
    state: TabNavigationState,
    event: TabNavigationEvent,
    policy: TabFocusPolicy,
): TabNavigationState = when (event) {
    is TabNavigationEvent.Focus -> {
        require(event.tabId.isNotBlank())
        state.copy(
            focusedTabId = event.tabId,
            selectedTabId = if (policy == TabFocusPolicy.FOCUS_SELECT) {
                event.tabId
            } else {
                state.selectedTabId
            },
        )
    }
    is TabNavigationEvent.Activate -> {
        require(event.tabId.isNotBlank())
        state.copy(focusedTabId = event.tabId, selectedTabId = event.tabId)
    }
}
