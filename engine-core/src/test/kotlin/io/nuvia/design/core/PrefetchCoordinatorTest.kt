package io.nuvia.design.core

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class PrefetchCoordinatorTest {
    @Test fun simultaneousRequestsAreDeduplicatedAndCached() {
        val calls = AtomicInteger()
        val gate = CountDownLatch(1)
        val coordinator = PrefetchCoordinator<String, String>(loader = PrefetchLoader { key, _ ->
            calls.incrementAndGet(); gate.await(2, TimeUnit.SECONDS)
            PrefetchLoadResult.Ready(key, 3)
        })
        try {
            val first = coordinator.request("a")
            val second = coordinator.request("a")
            assertSame(first, second)
            gate.countDown()
            assertIs<PrefetchState.Ready<String>>(first.completion.get(2, TimeUnit.SECONDS))
            assertEquals(1, calls.get())
            assertIs<PrefetchState.Ready<String>>(coordinator.request("a").state)
            assertEquals(1, calls.get())
        } finally { coordinator.close() }
    }

    @Test fun activeWorkersNeverExceedConfiguredConcurrency() {
        val active = AtomicInteger()
        val maximum = AtomicInteger()
        val release = CountDownLatch(1)
        val coordinator = PrefetchCoordinator<Int, Int>(
            PrefetchBudget(maxConcurrentRequests = 2, maxEntries = 8),
            PrefetchLoader { key, _ ->
                val now = active.incrementAndGet()
                maximum.updateAndGet { old -> maxOf(old, now) }
                release.await(2, TimeUnit.SECONDS)
                active.decrementAndGet()
                PrefetchLoadResult.Ready(key, 1)
            },
        )
        try {
            val handles = (1..4).map(coordinator::request)
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (maximum.get() < 2 && System.nanoTime() < deadline) Thread.yield()
            assertEquals(2, maximum.get())
            release.countDown()
            handles.forEach { it.completion.get(3, TimeUnit.SECONDS) }
        } finally { release.countDown(); coordinator.close() }
    }

    @Test fun cancellationIsCooperativeAndLateResultCannotEnterCache() {
        val started = CountDownLatch(1)
        val coordinator = PrefetchCoordinator<String, String>(loader = PrefetchLoader { key, token ->
            started.countDown()
            while (!token.isCancelled) Thread.sleep(2)
            PrefetchLoadResult.Ready(key, 1)
        })
        try {
            val old = coordinator.request("same")
            assertTrue(started.await(2, TimeUnit.SECONDS))
            old.cancel()
            assertIs<PrefetchState.Cancelled>(old.completion.get(1, TimeUnit.SECONDS))
            val fresh = coordinator.request("same")
            assertNotSame(old, fresh)
            // The first worker is cancelled and cannot publish a stale cache value.
            assertEquals(0, coordinator.cachedEntryCount())
            fresh.cancel()
        } finally { coordinator.close() }
    }

    @Test fun cacheEvictsLeastRecentlyUsedAndHonorsByteLimit() {
        val coordinator = PrefetchCoordinator<Int, String>(
            PrefetchBudget(maxConcurrentRequests = 2, maxEntries = 2, maxBytes = 5),
            PrefetchLoader { key, _ -> PrefetchLoadResult.Ready("$key", 3) },
        )
        try {
            coordinator.request(1).completion.get(2, TimeUnit.SECONDS)
            coordinator.request(2).completion.get(2, TimeUnit.SECONDS)
            coordinator.request(1).completion.get(2, TimeUnit.SECONDS) // await refresh before testing eviction order
            coordinator.request(3).completion.get(2, TimeUnit.SECONDS)
            assertEquals(1, coordinator.cachedEntryCount())
            assertEquals(3L, coordinator.cachedBytes())
            assertIs<PrefetchState.Ready<String>>(coordinator.request(3).state)
            assertIs<PrefetchState.Ready<String>>(coordinator.request(2).completion.get(2, TimeUnit.SECONDS))
        } finally { coordinator.close() }
    }

    @Test fun discardedValueAfterCancellationIsReleasedExactlyOnce() {
        // Regression D18: a value produced after cancellation was dropped
        // without any release hook (bitmap allocation leaked until GC).
        val discarded = java.util.Collections.synchronizedList(mutableListOf<String>())
        val started = CountDownLatch(1)
        val coordinator = PrefetchCoordinator<String, String>(
            loader = PrefetchLoader { key, token ->
                started.countDown()
                while (!token.isCancelled) Thread.sleep(2)
                PrefetchLoadResult.Ready(key, 1)
            },
            onDiscardedValue = { discarded += it },
        )
        try {
            val handle = coordinator.request("x")
            assertTrue(started.await(2, TimeUnit.SECONDS))
            handle.cancel()
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
            while (discarded.isEmpty() && System.nanoTime() < deadline) Thread.sleep(2)
            assertEquals(listOf("x"), discarded.toList())
            assertEquals(0, coordinator.cachedEntryCount())
        } finally { coordinator.close() }
    }

    @Test fun closeClearsCacheReferences() {
        val coordinator = PrefetchCoordinator<String, String>(
            loader = PrefetchLoader { key, _ -> PrefetchLoadResult.Ready(key, 3) },
        )
        coordinator.request("a").completion.get(2, TimeUnit.SECONDS)
        assertEquals(1, coordinator.cachedEntryCount())
        assertEquals(3L, coordinator.cachedBytes())
        coordinator.close()
        assertEquals(0, coordinator.cachedEntryCount())
        assertEquals(0L, coordinator.cachedBytes())
    }

    @Test fun emptyOfflineFailureAndInvalidByteSizesAreObservable() {
        val coordinator = PrefetchCoordinator<String, String>(loader = PrefetchLoader { key, _ ->
            when (key) {
                "empty" -> PrefetchLoadResult.Empty
                "offline" -> PrefetchLoadResult.Offline
                "bad" -> PrefetchLoadResult.Ready("bad", -1)
                else -> PrefetchLoadResult.Failure(IllegalStateException("boom"))
            }
        })
        try {
            assertIs<PrefetchState.Empty>(coordinator.request("empty").completion.get(2, TimeUnit.SECONDS))
            assertIs<PrefetchState.Offline>(coordinator.request("offline").completion.get(2, TimeUnit.SECONDS))
            assertIs<PrefetchState.Error>(coordinator.request("bad").completion.get(2, TimeUnit.SECONDS))
            assertIs<PrefetchState.Error>(coordinator.request("error").completion.get(2, TimeUnit.SECONDS))
        } finally { coordinator.close() }
    }
}
