package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CapabilityObservationCacheTest {
    private val capability = DeviceCapability.HDMI_INPUT
    private fun supported(until: Long = 2_000L) = CapabilityAssessment(
        CapabilityStatus.SUPPORTED,
        CapabilityEvidence(CapabilityEvidenceSource.SYSTEM_API, "Synthetic runtime probe.",
            CapabilityEvidenceScope.SESSION, 1_000L, validUntilEpochMillis = until),
    )

    @Test
    fun allTopologyDomainsInvalidateAndRejectLateCompletion() {
        for (domain in CapabilityTopologyDomain.entries) {
            val cache = CapabilityObservationCache()
            val old = cache.beginObservation(capability)
            assertTrue(cache.publish(old, supported()))
            val pending = cache.beginObservation(DeviceCapability.AV_INPUT)
            assertTrue(cache.invalidate(CapabilityTopologyEvent(domain, 1L)))
            assertEquals(1L, cache.generation())
            assertEquals(CapabilityStatus.UNKNOWN, cache.read(capability, 1_001L).status)
            assertFalse(cache.publish(pending, supported()))
            assertTrue(cache.snapshotAt(1_001L).isEmpty())
            val current = cache.beginObservation(capability)
            assertTrue(cache.publish(current, supported()))
            assertEquals(CapabilityStatus.SUPPORTED, cache.read(capability, 1_001L).status)
        }
    }

    @Test
    fun duplicateAndOutOfOrderEventsDoNotDiscardFreshObservation() {
        val cache = CapabilityObservationCache()
        assertTrue(cache.invalidate(CapabilityTopologyEvent(CapabilityTopologyDomain.DISPLAY, 4L)))
        assertTrue(cache.publish(cache.beginObservation(capability), supported()))
        assertFalse(cache.invalidate(CapabilityTopologyEvent(CapabilityTopologyDomain.DISPLAY, 4L)))
        assertFalse(cache.invalidate(CapabilityTopologyEvent(CapabilityTopologyDomain.DISPLAY, 3L)))
        assertEquals(1L, cache.generation())
        assertEquals(CapabilityStatus.SUPPORTED, cache.read(capability, 1_001L).status)
        assertTrue(cache.invalidate(CapabilityTopologyEvent(CapabilityTopologyDomain.AUDIO_OUTPUT, 4L)))
        assertEquals(CapabilityStatus.UNKNOWN, cache.read(capability, 1_001L).status)
    }

    @Test
    fun newerRequestWinsAndTicketCannotBeReplayedOrUsedByAnotherCache() {
        val cache = CapabilityObservationCache()
        val old = cache.beginObservation(capability)
        val current = cache.beginObservation(capability)
        assertFalse(cache.publish(old, supported()))
        assertFalse(CapabilityObservationCache().publish(current, supported()))
        assertTrue(cache.publish(current, supported()))
        assertFalse(cache.publish(current, CapabilityAssessment.unknown("Replay.")))
        assertEquals(CapabilityStatus.SUPPORTED, cache.read(capability, 1_001L).status)
    }

    @Test
    fun expiredCacheEvidenceDoesNotExposeAControlAndSnapshotIsDetached() {
        val cache = CapabilityObservationCache()
        assertTrue(cache.publish(cache.beginObservation(capability), supported()))
        assertEquals(CapabilityStatus.SUPPORTED, cache.read(capability, 2_000L).status)
        val expired = cache.snapshotAt(2_001L)
        assertEquals(CapabilityStatus.UNKNOWN, expired.getValue(capability).status)
        val profile = PhysicalSelectionRecord(PhysicalDeviceSelection.TELEVISION, 1L, 1_000L)
            .applyTo(DeviceCapabilityProfile.detected(PlatformAssessment.unknown("No platform proof."), capabilities = expired))
        assertEquals(CapabilityUiDisposition.HIDDEN, DeviceCapabilityUiPolicy.control(profile, capability, 2_001L))
        cache.invalidate(CapabilityTopologyEvent(CapabilityTopologyDomain.TV_INPUT, 1L))
        assertTrue(cache.snapshotAt(2_001L).isEmpty())
        assertEquals(CapabilityStatus.UNKNOWN, expired.getValue(capability).status)
    }
}
