package io.nuvia.design.core

/** Any of these topological changes may invalidate more than one capability. */
enum class CapabilityTopologyDomain {
    DISPLAY, TV_INPUT, AUDIO_OUTPUT,
}

/** Monotonic sequence within a domain, allocated by the current host observer. */
data class CapabilityTopologyEvent(val domain: CapabilityTopologyDomain, val sequence: Long) {
    init { require(sequence >= 0L) }
}

/**
 * Small session cache for runtime observations only. It never stores user
 * selections or static platform classification. The Android host owns events.
 *
 * Invalidate the whole dynamic cache on a topology change: dependencies between
 * display, audio and TV-input routes are not guaranteed by OEMs. A generation
 * ticket prevents late asynchronous probes from restoring obsolete observations.
 */
class CapabilityObservationCache {
    class Ticket internal constructor(
        internal val owner: CapabilityObservationCache,
        internal val generation: Long,
        internal val request: Long,
        val capability: DeviceCapability,
    )

    private var generation = 0L
    private var requestSequence = 0L
    private val lastEvent = mutableMapOf<CapabilityTopologyDomain, Long>()
    private val latestRequests = mutableMapOf<DeviceCapability, Long>()
    private val observations = mutableMapOf<DeviceCapability, CapabilityAssessment>()

    @Synchronized
    fun generation(): Long = generation

    @Synchronized
    fun beginObservation(capability: DeviceCapability): Ticket {
        check(requestSequence < Long.MAX_VALUE) { "Observation sequence exhausted." }
        val request = ++requestSequence
        latestRequests[capability] = request
        return Ticket(this, generation, request, capability)
    }

    @Synchronized
    fun invalidate(event: CapabilityTopologyEvent): Boolean {
        val prior = lastEvent[event.domain]
        if (prior != null && event.sequence <= prior) return false
        check(generation < Long.MAX_VALUE) { "Topology generation exhausted." }
        lastEvent[event.domain] = event.sequence
        generation++
        observations.clear()
        latestRequests.clear()
        return true
    }

    @Synchronized
    fun publish(ticket: Ticket, assessment: CapabilityAssessment): Boolean {
        if (ticket.owner !== this || ticket.generation != generation ||
            latestRequests[ticket.capability] != ticket.request) return false
        latestRequests.remove(ticket.capability)
        observations[ticket.capability] = assessment
        return true
    }

    @Synchronized
    fun read(capability: DeviceCapability, nowEpochMillis: Long): CapabilityAssessment =
        observations[capability]?.effectiveAt(nowEpochMillis)
            ?: CapabilityAssessment.unknown("No current topology-generation observation for $capability.")

    /** Detached snapshot; consumers must obtain a fresh snapshot after invalidation. */
    @Synchronized
    fun snapshotAt(nowEpochMillis: Long): Map<DeviceCapability, CapabilityAssessment> =
        observations.mapValues { (_, assessment) -> assessment.effectiveAt(nowEpochMillis) }.toMap()
}
