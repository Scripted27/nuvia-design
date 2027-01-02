package io.nuvia.design.core

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** NUV-PIS-006: real cancellation by request/key/screen, counters, no stale delivery. */
class ImageCancellationTest {

    @Test fun cancelBeforeStartNeverRunsLoader() {
        val gate = CountDownLatch(1)
        val calls = AtomicInteger()
        val coordinator = PrefetchCoordinator<String, String>(
            PrefetchBudget(maxConcurrentRequests = 1, maxEntries = 8),
            PrefetchLoader { key, _ ->
                calls.incrementAndGet()
                gate.await(2, TimeUnit.SECONDS)
                PrefetchLoadResult.Ready(key, 1)
            },
        )
        try {
            val first = coordinator.request("first")
            val queued = coordinator.request("queued")
            assertTrue(coordinator.cancel("queued"))
            assertIs<PrefetchState.Cancelled>(queued.completion.get(1, TimeUnit.SECONDS))
            gate.countDown()
            assertIs<PrefetchState.Ready<String>>(first.completion.get(2, TimeUnit.SECONDS))
            assertEquals(1, calls.get(), "cancelled queued load must never start decoding")
            val counters = coordinator.counters()
            assertEquals(2, counters.started)
            assertEquals(1, counters.cancelled)
            assertEquals(1, counters.completedReady)
        } finally { gate.countDown(); coordinator.close() }
    }

    @Test fun cancelDuringLoadDeliversNothingAndCachesNothing() {
        val started = CountDownLatch(1)
        val coordinator = PrefetchCoordinator<String, String>(loader = PrefetchLoader { key, token ->
            started.countDown()
            while (!token.isCancelled) Thread.sleep(2)
            // Late result after cancellation must be discarded, never cached.
            PrefetchLoadResult.Ready(key, 1)
        })
        try {
            val handle = coordinator.request("img")
            assertTrue(started.await(2, TimeUnit.SECONDS))
            handle.cancel()
            handle.cancel() // repeated cancel is a no-op, counted once
            assertIs<PrefetchState.Cancelled>(handle.completion.get(1, TimeUnit.SECONDS))
            Thread.sleep(50)
            assertEquals(0, coordinator.cachedEntryCount())
            assertEquals(1, coordinator.counters().cancelled)
            assertEquals(0, coordinator.counters().completedReady)
        } finally { coordinator.close() }
    }

    @Test fun cancelAfterCompletionIsNoOpAndCacheSurvives() {
        val coordinator = PrefetchCoordinator<String, String>(
            loader = PrefetchLoader { key, _ -> PrefetchLoadResult.Ready(key, 1) },
        )
        try {
            val handle = coordinator.request("done")
            assertIs<PrefetchState.Ready<String>>(handle.completion.get(2, TimeUnit.SECONDS))
            assertFalse(coordinator.cancel("done"))
            handle.cancel()
            assertIs<PrefetchState.Ready<String>>(coordinator.request("done").state)
            val counters = coordinator.counters()
            assertEquals(1, counters.cacheHits)
            assertEquals(0, counters.cancelled)
        } finally { coordinator.close() }
    }

    @Test fun scopeCancelsWholeScreenAndClosedScopeCancelsNewTracks() {
        val started = CountDownLatch(3)
        val coordinator = PrefetchCoordinator<Int, Int>(
            PrefetchBudget(maxConcurrentRequests = 4, maxEntries = 16),
            PrefetchLoader { key, token ->
                started.countDown()
                while (!token.isCancelled) Thread.sleep(2)
                PrefetchLoadResult.Ready(key, 1)
            },
        )
        try {
            val scope = PrefetchScope()
            val handles = (1..3).map { scope.track(coordinator.request(it)) }
            assertTrue(started.await(2, TimeUnit.SECONDS))
            assertEquals(3, scope.activeCount())
            scope.close()
            handles.forEach {
                assertIs<PrefetchState.Cancelled>(it.completion.get(1, TimeUnit.SECONDS))
            }
            assertEquals(3, coordinator.counters().cancelled)
            val late = scope.track(coordinator.request(99))
            assertIs<PrefetchState.Cancelled>(late.completion.get(1, TimeUnit.SECONDS))
        } finally { coordinator.close() }
    }

    @Test fun cancelMatchingCancelsOneGridPrefixOnly() {
        val coordinator = PrefetchCoordinator<String, String>(
            PrefetchBudget(maxConcurrentRequests = 4, maxEntries = 16),
            PrefetchLoader { key, token ->
                while (!token.isCancelled) Thread.sleep(2)
                PrefetchLoadResult.Ready(key, 1)
            },
        )
        try {
            val grid = listOf("grid/a", "grid/b").map(coordinator::request)
            val hero = coordinator.request("hero/main")
            assertEquals(2, coordinator.cancelMatching { it.startsWith("grid/") })
            grid.forEach { assertIs<PrefetchState.Cancelled>(it.completion.get(1, TimeUnit.SECONDS)) }
            assertEquals(1, coordinator.inFlightCount())
            hero.cancel()
            assertEquals(3, coordinator.counters().cancelled)
        } finally { coordinator.close() }
    }

    @Test fun rapidScrollCancelsStaleRowsAndFreshDataStillLoads() {
        val coordinator = PrefetchCoordinator<Int, Int>(
            PrefetchBudget(maxConcurrentRequests = 2, maxEntries = 32, maxBytes = 1024),
            PrefetchLoader { key, token ->
                // Slow decode; cooperative check every millisecond.
                repeat(200) {
                    token.throwIfCancelled()
                    Thread.sleep(1)
                }
                PrefetchLoadResult.Ready(key, 1)
            },
        )
        try {
            // Fast scroll: three screens of rows requested then abandoned.
            repeat(3) { screen ->
                val scope = PrefetchScope()
                (0 until 6).forEach { row -> scope.track(coordinator.request(screen * 100 + row)) }
                Thread.sleep(10)
                scope.close()
            }
            val fresh = coordinator.request(999)
            assertIs<PrefetchState.Ready<Int>>(fresh.completion.get(3, TimeUnit.SECONDS))
            val counters = coordinator.counters()
            assertTrue(counters.cancelled >= 12, "stale rows cancelled: $counters")
            assertEquals(counters.started, counters.terminated, "every start terminates once: $counters")
        } finally { coordinator.close() }
    }

    @Test fun cancellationListenersRunOnceAndImmediatelyWhenLate() {
        val token = PrefetchCancellation()
        val calls = AtomicInteger()
        assertTrue(token.onCancel { calls.incrementAndGet() })
        assertTrue(token.cancel())
        assertFalse(token.cancel())
        assertEquals(1, calls.get())
        assertFalse(token.onCancel { calls.incrementAndGet() })
        assertEquals(2, calls.get(), "late listener runs immediately")
    }

    @Test fun failureEmptyOfflineCountersAreExact() {
        val coordinator = PrefetchCoordinator<String, String>(loader = PrefetchLoader { key, _ ->
            when (key) {
                "empty" -> PrefetchLoadResult.Empty
                "offline" -> PrefetchLoadResult.Offline
                else -> PrefetchLoadResult.Failure(IllegalStateException("boom"))
            }
        })
        try {
            listOf("empty", "offline", "error").forEach {
                coordinator.request(it).completion.get(2, TimeUnit.SECONDS)
            }
            val counters = coordinator.counters()
            assertEquals(3, counters.started)
            assertEquals(1, counters.completedEmpty)
            assertEquals(1, counters.completedOffline)
            assertEquals(1, counters.failed)
            assertEquals(3, counters.terminated)
        } finally { coordinator.close() }
    }

    @Test fun sharedKeyCancellationIsSharedAndReRequestRestartsCleanly() {
        // NUV-PIS-007: documented policy, no refcount. Two screens share one
        // deduplicated load; closing one scope cancels it for both, and a
        // fresh request for the same key restarts and caches normally.
        val started = CountDownLatch(1)
        val calls = AtomicInteger()
        val coordinator = PrefetchCoordinator<String, String>(
            loader = PrefetchLoader { key, token ->
                if (calls.incrementAndGet() == 1) {
                    started.countDown()
                    while (!token.isCancelled) Thread.sleep(2)
                }
                PrefetchLoadResult.Ready(key, 1)
            },
        )
        try {
            val screenA = PrefetchScope()
            val screenB = PrefetchScope()
            val a = screenA.track(coordinator.request("shared"))
            val b = screenB.track(coordinator.request("shared"))
            assertTrue(started.await(2, TimeUnit.SECONDS))
            assertEquals(1, calls.get(), "deduplicated: one loader call")
            screenA.close()
            assertIs<PrefetchState.Cancelled>(a.completion.get(1, TimeUnit.SECONDS))
            assertIs<PrefetchState.Cancelled>(b.completion.get(1, TimeUnit.SECONDS))
            assertEquals(0, coordinator.cachedEntryCount())
            // Reopening (new scope) and re-requesting the key works cleanly.
            val reopened = PrefetchScope()
            val again = reopened.track(coordinator.request("shared"))
            assertIs<PrefetchState.Ready<String>>(again.completion.get(2, TimeUnit.SECONDS))
            assertEquals(2, calls.get())
            assertEquals(1, coordinator.cachedEntryCount())
            assertTrue(screenA.isClosed)
            assertFalse(reopened.isClosed)
            screenB.close(); reopened.close()
            assertTrue(reopened.isClosed)
        } finally { coordinator.close() }
    }
}
