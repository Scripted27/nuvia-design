package io.nuvia.design.core

/**
 * Platform-neutral snapshot of the visible position inside one tab.
 *
 * Adapters map these values to their native list/scroll state. The engine stores
 * stable item identity and list coordinates, but never owns Compose or Android
 * state objects.
 */
data class TabViewportState(
    val focusedItemId: String? = null,
    val firstVisibleItemIndex: Int = 0,
    val firstVisibleItemScrollOffsetPx: Int = 0,
) {
    init {
        require(focusedItemId == null || focusedItemId.isNotBlank()) {
            "Focused item id must be null or non-blank."
        }
        require(firstVisibleItemIndex >= 0) { "Visible item index must be non-negative." }
        require(firstVisibleItemScrollOffsetPx >= 0) { "Scroll offset must be non-negative." }
    }
}

/**
 * Bounded per-tab viewport memory.
 *
 * Reads refresh recency; saving an existing tab replaces its snapshot without
 * consuming another slot. The least recently used tab is evicted when capacity
 * is exceeded. All public operations are synchronized.
 */
class TabViewportMemory(private val maxTabs: Int = 5) {
    private val states = object : LinkedHashMap<String, TabViewportState>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, TabViewportState>?,
        ): Boolean = size > maxTabs
    }

    init {
        require(maxTabs > 0) { "Maximum remembered tabs must be positive." }
    }

    @Synchronized
    fun save(tabId: String, state: TabViewportState) {
        require(tabId.isNotBlank()) { "Tab id must not be blank." }
        states[tabId] = state
    }

    /** Returns and marks the snapshot as recently used, or null when absent. */
    @Synchronized
    fun restore(tabId: String): TabViewportState? {
        require(tabId.isNotBlank()) { "Tab id must not be blank." }
        return states[tabId]
    }

    @Synchronized
    fun remove(tabId: String): Boolean {
        require(tabId.isNotBlank()) { "Tab id must not be blank." }
        return states.remove(tabId) != null
    }

    @Synchronized
    fun clear() {
        states.clear()
    }

    @Synchronized
    fun size(): Int = states.size
}
