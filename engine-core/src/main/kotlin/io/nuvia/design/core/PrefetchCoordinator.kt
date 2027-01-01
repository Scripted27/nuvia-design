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

/** Cooperative cancellation signal; loaders should check it around blocking/work units. */
class PrefetchCancellation internal constructor() {
    private val cancelled = AtomicBoolean(false)
    val isCancelled: Boolean get() = cancelled.get()
    internal fun cancel(): Boolean = cancelled.compareAndSet(false, true)
    fun throwIfCancelled() {
        if (isCancelled) throw PrefetchCancelledException()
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
                if (result.sizeBytes < 0L) PrefetchState.Error(
                    IllegalArgumentException("sizeBytes must be non-negative"),
                ) else PrefetchState.Ready(result.value, result.sizeBytes)
            }
            PrefetchLoadResult.Empty -> PrefetchState.Empty
            is PrefetchLoadResult.Failure -> PrefetchState.Error(result.cause)
            PrefetchLoadResult.Offline -> PrefetchState.Offline
        }

        synchronized(lock) {
            val current = inFlight[key]
            if (current?.handle !== handle || cancellation.isCancelled || closed) return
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
        }
        executor.shutdownNow()
    }
}
