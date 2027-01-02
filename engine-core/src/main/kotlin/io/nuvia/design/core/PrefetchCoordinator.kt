package io.nuvia.design.core

import java.io.Closeable
import java.util.LinkedHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CompletableFuture
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Observable lifecycle of one prefetch request. */
sealed interface PrefetchState<out V> {
    data object Loading : PrefetchState<Nothing>
    data class Ready<V>(val value: V, val sizeBytes: Long) : PrefetchState<V>
    data object Empty : PrefetchState<Nothing>
    data class Error(val cause: Throwable) : PrefetchState<Nothing>
    data object Offline : PrefetchState<Nothing>
    data object Cancelled : PrefetchState<Nothing>
}

/** Result returned by an injected loader. */
sealed interface PrefetchLoadResult<out V> {
    data class Ready<V>(val value: V, val sizeBytes: Long) : PrefetchLoadResult<V>
    data object Empty : PrefetchLoadResult<Nothing>
    data class Failure(val cause: Throwable) : PrefetchLoadResult<Nothing>
    data object Offline : PrefetchLoadResult<Nothing>
}

/**
 * Cooperative cancellation signal; loaders should check it around blocking/work units.
 *
 * Hosts may create their own token for direct loads (for example
 * `AndroidImagePipeline.loadUncached`) and cancel it from any thread.
 * Listeners registered with [onCancel] run exactly once, on the cancelling
 * thread, so adapters can interrupt blocking network/file work (disconnect,
 * close stream) instead of waiting for the next cooperative check. A
 * listener registered after cancellation runs immediately.
 */
class PrefetchCancellation {
    private val cancelled = AtomicBoolean(false)
    private val listeners = mutableListOf<() -> Unit>()
    val isCancelled: Boolean get() = cancelled.get()

    /** Registers [listener]; returns false when already cancelled (listener ran immediately). */
    fun onCancel(listener: () -> Unit): Boolean {
        synchronized(listeners) {
            if (!cancelled.get()) {
                listeners += listener
                return true
            }
        }
        runCatching { listener() }
        return false
    }

    /** Cancels once; returns true only for the call that performed the cancellation. */
    fun cancel(): Boolean {
        if (!cancelled.compareAndSet(false, true)) return false
        val toRun = synchronized(listeners) {
            val copy = listeners.toList()
            listeners.clear()
            copy
        }
        toRun.forEach { runCatching { it() } }
        return true
    }

    fun throwIfCancelled() {
        if (isCancelled) throw PrefetchCancelledException()
    }
}

/** Observable counters; every published terminal state is counted exactly once. */
data class PrefetchCounters(
    val started: Long = 0,
    val cacheHits: Long = 0,
    val completedReady: Long = 0,
    val completedEmpty: Long = 0,
    val completedOffline: Long = 0,
    val failed: Long = 0,
    val cancelled: Long = 0,
) {
    val terminated: Long
        get() = completedReady + completedEmpty + completedOffline + failed + cancelled
}

/**
 * Screen-scoped cancellation: track every handle a screen/grid/row requests,
 * then [cancelAll] (or [close]) when it leaves composition. Cancelling a
 * handle whose key is shared with another consumer cancels the shared load,
 * matching the coordinator's deduplication contract; re-requesting the key
 * afterwards starts a fresh load and no stale result can enter the cache.
 */
class PrefetchScope : Closeable {
    private val lock = Any()
    private val handles = mutableSetOf<PrefetchHandle<*>>()
    private var closed = false

    fun <V : Any> track(handle: PrefetchHandle<V>): PrefetchHandle<V> {
        val cancelNow = synchronized(lock) {
            if (closed) true else {
                handles += handle
                false
            }
        }
        if (cancelNow) {
            handle.cancel()
        } else {
            handle.completion.whenComplete { _, _ -> synchronized(lock) { handles -= handle } }
        }
        return handle
    }

    fun activeCount(): Int = synchronized(lock) { handles.size }

    /** True after [close]: tracking then cancels immediately; create a fresh scope instead of reusing this one. */
    val isClosed: Boolean get() = synchronized(lock) { closed }

    /** Cancels every tracked in-flight handle; returns how many were tracked. */
    fun cancelAll(): Int {
        val snapshot = synchronized(lock) {
            val copy = handles.toList()
            handles.clear()
            copy
        }
        snapshot.forEach { it.cancel() }
        return snapshot.size
    }

    override fun close() {
        synchronized(lock) { closed = true }
        cancelAll()
    }
}

class PrefetchCancelledException : RuntimeException("Prefetch request cancelled")

fun interface PrefetchLoader<K : Any, V : Any> {
    fun load(key: K, cancellation: PrefetchCancellation): PrefetchLoadResult<V>
}

/** A stable handle shared by simultaneous requests for the same key. */
class PrefetchHandle<V : Any> internal constructor(
    initial: PrefetchState<V>,
    private val cancelAction: () -> Unit,
) {
    @Volatile var state: PrefetchState<V> = initial
        internal set
    val completion: CompletableFuture<PrefetchState<V>> = CompletableFuture()
    fun cancel() = cancelAction()
    internal fun finish(value: PrefetchState<V>) {
        state = value
        completion.complete(value)
    }
}

/**
 * JVM-only bounded prefetch coordinator. Active workers and queued tasks are bounded;
 * equal in-flight keys share one handle. The access-order cache is bounded by both
 * entry count and declared payload bytes (the caller supplies an honest size estimate).
 */
class PrefetchCoordinator<K : Any, V : Any>(
    private val budget: PrefetchBudget = PrefetchBudget(),
    private val loader: PrefetchLoader<K, V>,
    /**
     * Called for a produced value that will never be delivered nor cached
     * (request cancelled or coordinator closed before publication, or an
     * invalid declared size). The value was never handed out, so the host
     * may release it here (for example recycle a bitmap). Evicted or
     * close-cleared cached values are *not* reported: they may still be in
     * use by a consumer, so only their cache reference is dropped.
     */
    private val onDiscardedValue: (V) -> Unit = {},
) : Closeable {
    private data class CacheEntry<V>(val value: V, val sizeBytes: Long)
    private data class Request<V : Any>(
        val cancellation: PrefetchCancellation,
        val handle: PrefetchHandle<V>,
    )

    private val lock = Any()
    private val inFlight = HashMap<K, Request<V>>()
    private val cache = LinkedHashMap<K, CacheEntry<V>>(16, 0.75f, true)
    private var cachedBytes = 0L
    private var closed = false
    private val startedCount = AtomicLong()
    private val cacheHitCount = AtomicLong()
    private val readyCount = AtomicLong()
    private val emptyCount = AtomicLong()
    private val offlineCount = AtomicLong()
    private val failedCount = AtomicLong()
    private val cancelledCount = AtomicLong()
    private val executor = ThreadPoolExecutor(
        budget.maxConcurrentRequests,
        budget.maxConcurrentRequests,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue(maxOf(1, budget.maxEntries)),
        { runnable -> Thread(runnable, "nuvia-prefetch").apply { isDaemon = true } },
        ThreadPoolExecutor.AbortPolicy(),
    )

    fun request(key: K): PrefetchHandle<V> = synchronized(lock) {
        check(!closed) { "PrefetchCoordinator is closed" }
        cache[key]?.let { entry ->
            cacheHitCount.incrementAndGet()
            return@synchronized completed(PrefetchState.Ready(entry.value, entry.sizeBytes))
        }
        inFlight[key]?.let { return@synchronized it.handle }

        val cancellation = PrefetchCancellation()
        lateinit var handle: PrefetchHandle<V>
        handle = PrefetchHandle(PrefetchState.Loading) { cancelRequest(key, handle) }
        inFlight[key] = Request(cancellation, handle)
        startedCount.incrementAndGet()
        try {
            executor.execute { performLoad(key, cancellation, handle) }
        } catch (rejected: RejectedExecutionException) {
            inFlight.remove(key)
            failedCount.incrementAndGet()
            handle.finish(PrefetchState.Error(rejected))
        }
        handle
    }

    fun cancel(key: K): Boolean = synchronized(lock) {
        val request = inFlight[key] ?: return@synchronized false
        cancelLocked(key, request)
    }

    fun cancelAll() = synchronized(lock) {
        inFlight.toList().forEach { (key, request) -> cancelLocked(key, request) }
    }

    /** Cancels every in-flight request whose key matches; returns how many were cancelled. */
    fun cancelMatching(predicate: (K) -> Boolean): Int = synchronized(lock) {
        inFlight.toList().count { (key, request) -> predicate(key) && cancelLocked(key, request) }
    }

    fun counters(): PrefetchCounters = PrefetchCounters(
        started = startedCount.get(),
        cacheHits = cacheHitCount.get(),
        completedReady = readyCount.get(),
        completedEmpty = emptyCount.get(),
        completedOffline = offlineCount.get(),
        failed = failedCount.get(),
        cancelled = cancelledCount.get(),
    )

    fun cachedEntryCount(): Int = synchronized(lock) { cache.size }
    fun cachedBytes(): Long = synchronized(lock) { cachedBytes }
    fun inFlightCount(): Int = synchronized(lock) { inFlight.size }

    private fun performLoad(key: K, cancellation: PrefetchCancellation, handle: PrefetchHandle<V>) {
        val result: PrefetchLoadResult<V> = try {
            cancellation.throwIfCancelled()
            loader.load(key, cancellation)
        } catch (cancelled: PrefetchCancelledException) {
            // Cancellation already published/counted by cancelLocked; a loader
            // throwing this without a cancellation is a plain failure.
            if (cancellation.isCancelled) return
            PrefetchLoadResult.Failure(cancelled)
        } catch (failure: Throwable) {
            PrefetchLoadResult.Failure(failure)
        }

        val state: PrefetchState<V> = when (result) {
            is PrefetchLoadResult.Ready -> {
                if (result.sizeBytes < 0L) {
                    runCatching { onDiscardedValue(result.value) }
                    PrefetchState.Error(
                        IllegalArgumentException("sizeBytes must be non-negative"),
                    )
                } else PrefetchState.Ready(result.value, result.sizeBytes)
            }
            PrefetchLoadResult.Empty -> PrefetchState.Empty
            is PrefetchLoadResult.Failure -> PrefetchState.Error(result.cause)
            PrefetchLoadResult.Offline -> PrefetchState.Offline
        }

        var discarded: V? = null
        synchronized(lock) {
            val current = inFlight[key]
            if (current?.handle !== handle || cancellation.isCancelled || closed) {
                if (state is PrefetchState.Ready) discarded = state.value
                return@synchronized
            }
            inFlight.remove(key)
            when (state) {
                is PrefetchState.Ready -> readyCount.incrementAndGet()
                PrefetchState.Empty -> emptyCount.incrementAndGet()
                PrefetchState.Offline -> offlineCount.incrementAndGet()
                is PrefetchState.Error -> failedCount.incrementAndGet()
                else -> Unit
            }
            if (state is PrefetchState.Ready) cacheValue(key, state.value, state.sizeBytes)
            handle.finish(state)
        }
        // Outside the lock: the host release hook may call back in.
        discarded?.let { runCatching { onDiscardedValue(it) } }
    }

    private fun cacheValue(key: K, value: V, sizeBytes: Long) {
        if (budget.maxEntries == 0 || sizeBytes > budget.maxBytes || budget.maxBytes == 0L) return
        cache.remove(key)?.let { cachedBytes -= it.sizeBytes }
        while (cache.isNotEmpty() &&
            (cache.size >= budget.maxEntries || sizeBytes > budget.maxBytes - cachedBytes)
        ) {
            val eldest = cache.entries.iterator().next()
            cachedBytes -= eldest.value.sizeBytes
            cache.remove(eldest.key)
        }
        cache[key] = CacheEntry(value, sizeBytes)
        cachedBytes += sizeBytes
    }

    private fun cancelRequest(key: K, handle: PrefetchHandle<V>) = synchronized(lock) {
        val request = inFlight[key] ?: return@synchronized
        if (request.handle === handle) cancelLocked(key, request)
    }

    private fun cancelLocked(key: K, request: Request<V>): Boolean {
        if (inFlight[key]?.handle !== request.handle) return false
        inFlight.remove(key)
        cancelledCount.incrementAndGet()
        request.cancellation.cancel()
        request.handle.finish(PrefetchState.Cancelled)
        return true
    }

    private fun completed(state: PrefetchState<V>): PrefetchHandle<V> =
        PrefetchHandle(state) {}.also { it.finish(state) }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            inFlight.toList().forEach { (key, request) -> cancelLocked(key, request) }
            // Release cache references; values may still be in use, so they
            // are dropped, not destroyed.
            cache.clear()
            cachedBytes = 0L
        }
        executor.shutdownNow()
    }
}
