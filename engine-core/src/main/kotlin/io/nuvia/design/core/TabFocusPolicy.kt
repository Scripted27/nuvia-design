package io.nuvia.design.core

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

data class TabNavigationEntry(
    val id: String,
    val enabled: Boolean = true,
) {
    init {
        require(id.isNotBlank()) { "Tab id must not be blank." }
    }
}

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

/**
 * Availability-aware reducer for adapters that own a dynamic tab list.
 * Unknown/disabled destinations are ignored; stale state references are cleared.
 */
fun reduceTabNavigation(
    state: TabNavigationState,
    event: TabNavigationEvent,
    policy: TabFocusPolicy,
    tabs: List<TabNavigationEntry>,
): TabNavigationState {
    val ids = tabs.map { it.id }
    require(ids.distinct().size == ids.size) { "Tab ids must be unique." }
    val enabledIds = tabs.asSequence().filter { it.enabled }.map { it.id }.toSet()
    val normalized = state.copy(
        focusedTabId = state.focusedTabId?.takeIf { it in enabledIds },
        selectedTabId = state.selectedTabId?.takeIf { it in enabledIds },
    )
    val requestedId = when (event) {
        is TabNavigationEvent.Focus -> event.tabId
        is TabNavigationEvent.Activate -> event.tabId
    }
    if (requestedId !in enabledIds) return normalized
    return reduceTabNavigation(normalized, event, policy)
}
