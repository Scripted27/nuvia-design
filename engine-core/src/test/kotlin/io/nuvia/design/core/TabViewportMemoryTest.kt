package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class TabViewportMemoryTest {
    @Test
    fun restoresStableFocusAndScrollCoordinates() {
        val memory = TabViewportMemory()
        val snapshot = TabViewportState(
            focusedItemId = "movie-42",
            firstVisibleItemIndex = 7,
            firstVisibleItemScrollOffsetPx = 19,
        )

        memory.save("library", snapshot)

        assertEquals(snapshot, memory.restore("library"))
    }

    @Test
    fun updatingExistingTabReplacesSnapshotWithoutGrowingMemory() {
        val memory = TabViewportMemory(maxTabs = 2)
        memory.save("home", TabViewportState(firstVisibleItemIndex = 1))
        memory.save("home", TabViewportState(firstVisibleItemIndex = 4))

        assertEquals(1, memory.size())
        assertEquals(4, memory.restore("home")?.firstVisibleItemIndex)
    }

    @Test
    fun restoreRefreshesRecencyBeforeLeastRecentlyUsedEviction() {
        val memory = TabViewportMemory(maxTabs = 2)
        memory.save("home", TabViewportState(firstVisibleItemIndex = 1))
        memory.save("library", TabViewportState(firstVisibleItemIndex = 2))
        assertEquals(1, memory.restore("home")?.firstVisibleItemIndex)

        memory.save("settings", TabViewportState(firstVisibleItemIndex = 3))

        assertNull(memory.restore("library"))
        assertEquals(1, memory.restore("home")?.firstVisibleItemIndex)
        assertEquals(3, memory.restore("settings")?.firstVisibleItemIndex)
        assertEquals(2, memory.size())
    }

    @Test
    fun removingOneTabDoesNotAffectOtherSnapshots() {
        val memory = TabViewportMemory()
        memory.save("home", TabViewportState(firstVisibleItemIndex = 1))
        memory.save("library", TabViewportState(firstVisibleItemIndex = 2))

        assertTrue(memory.remove("home"))
        assertFalse(memory.remove("home"))
        assertNull(memory.restore("home"))
        assertEquals(2, memory.restore("library")?.firstVisibleItemIndex)
    }

    @Test
    fun clearReleasesEveryRememberedTab() {
        val memory = TabViewportMemory()
        memory.save("home", TabViewportState())
        memory.save("library", TabViewportState())

        memory.clear()

        assertEquals(0, memory.size())
        assertNull(memory.restore("home"))
        assertNull(memory.restore("library"))
    }

    @Test
    fun rejectsInvalidCapacityAndTabIdentifiers() {
        assertFailsWith<IllegalArgumentException> { TabViewportMemory(maxTabs = 0) }
        val memory = TabViewportMemory()
        assertFailsWith<IllegalArgumentException> { memory.save(" ", TabViewportState()) }
        assertFailsWith<IllegalArgumentException> { memory.restore("") }
        assertFailsWith<IllegalArgumentException> { memory.remove(" ") }
    }

    @Test
    fun viewportSnapshotRejectsInvalidFocusAndScrollValues() {
        assertFailsWith<IllegalArgumentException> { TabViewportState(focusedItemId = " ") }
        assertFailsWith<IllegalArgumentException> { TabViewportState(firstVisibleItemIndex = -1) }
        assertFailsWith<IllegalArgumentException> {
            TabViewportState(firstVisibleItemScrollOffsetPx = -1)
        }
    }
}
