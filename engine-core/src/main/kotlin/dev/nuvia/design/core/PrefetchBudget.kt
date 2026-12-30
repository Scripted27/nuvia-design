package dev.nuvia.design.core

enum class NavigationDirection { FORWARD, BACKWARD }

data class PrefetchBudget(
    val maxConcurrentRequests: Int = 2,
    val maxEntries: Int = 4,
    val maxBytes: Long = 8L * 1024L * 1024L,
    val adjacentTabs: Int = 1,
) {
    init {
        require(maxConcurrentRequests in 1..8)
        require(maxEntries >= 0)
        require(maxBytes >= 0L)
        require(adjacentTabs in 0..2)
    }
}

/**
 * Pure planning function: the caller owns loading, cancellation, caching and
 * byte accounting. At most [PrefetchBudget.adjacentTabs] neighbors are proposed.
 */
fun planAdjacentPrefetch(
    selectedIndex: Int,
    tabCount: Int,
    direction: NavigationDirection,
    budget: PrefetchBudget,
): List<Int> {
    require(tabCount >= 0)
    require(selectedIndex in 0 until tabCount || (tabCount == 0 && selectedIndex == -1))
    if (tabCount == 0 || budget.adjacentTabs == 0 || budget.maxEntries == 0) return emptyList()

    val primaryStep = if (direction == NavigationDirection.FORWARD) 1 else -1
    val candidates = buildList {
        for (distance in 1..budget.adjacentTabs) {
            add(selectedIndex + primaryStep * distance)
            add(selectedIndex - primaryStep * distance)
        }
    }
    return candidates
        .asSequence()
        .filter { it in 0 until tabCount }
        .distinct()
        .take(minOf(budget.adjacentTabs * 2, budget.maxEntries))
        .toList()
}
