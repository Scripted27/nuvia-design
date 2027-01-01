package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeviceTopologySignalsTest {
    @Test
    fun everyConnectionTypeRemainsUnknownAsPhysicalFamily() {
        for (connection in DisplayConnection.entries) {
            val hint = DisplayConnectionHint(connection, "Example television or projector", "a".repeat(64), 100L)
            val detection = hint.physicalDetection()
            assertEquals(PhysicalDeviceKind.UNKNOWN, detection.kind)
            val p = DeviceCapabilityProfile.detected(PlatformAssessment.unknown("No certification proof."), detection)
            assertEquals(PhysicalDeviceKind.UNKNOWN, p.physicalDeviceKindAt(100L))
            assertEquals(PlatformClassification.UNKNOWN, p.platformAt(100L).classification)
        }
    }

    @Test
    fun unknownAndMissingDescriptorsAreValidButInvalidDigestsAreRejected() {
        val hint = DisplayConnectionHint(DisplayConnection.UNKNOWN, observedAtEpochMillis = 0L)
        assertEquals(PhysicalDeviceKind.UNKNOWN, hint.physicalDetection().kind)
        assertFailsWith<IllegalArgumentException> {
            DisplayConnectionHint(DisplayConnection.DIRECT, edidSha256 = "not-a-digest", observedAtEpochMillis = 0L)
        }
    }

    @Test
    fun provenanceBoundariesAreExplicitAndSeparate() {
        assertEquals(DeviceSignalBoundary.PLATFORM_CATEGORY_ONLY, DeviceSignalProvenance.CDD_CATEGORY.boundary)
        assertEquals(DeviceSignalBoundary.PLATFORM_CATEGORY_ONLY, DeviceSignalProvenance.LEANBACK_FEATURE.boundary)
        for (source in listOf(DeviceSignalProvenance.DISPLAY_NAME, DeviceSignalProvenance.DISPLAY_EDID,
            DeviceSignalProvenance.DISPLAY_CONNECTION)) {
            assertEquals(DeviceSignalBoundary.TOPOLOGY_ONLY, source.boundary)
        }
        assertEquals(DeviceSignalBoundary.EXPOSED_CAPABILITY_ONLY, DeviceSignalProvenance.TV_INPUT_FRAMEWORK.boundary)
        assertEquals(DeviceSignalBoundary.RESTRICTED_OBSERVATION_ONLY, DeviceSignalProvenance.HDMI_CEC.boundary)
        assertEquals(DeviceSignalBoundary.PACKAGE_HINT_ONLY, DeviceSignalProvenance.PACKAGE_PRESENCE.boundary)
    }
}
