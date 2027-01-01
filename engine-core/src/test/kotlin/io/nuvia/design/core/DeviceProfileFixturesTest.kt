package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Project specifications as synthetic fixtures, never evidence of a physical test. */
class DeviceProfileFixturesTest {
    private val now = 10_000L
    private fun fixturePlatform(classification: PlatformClassification, description: String) =
        PlatformAssessment(
            classification,
            evidence = CapabilityEvidence(
                CapabilityEvidenceSource.PROVIDER_CONFIRMED,
                "SYNTHETIC TEST FIXTURE ONLY: $description",
                CapabilityEvidenceScope.BUILD,
                observedAtEpochMillis = now,
            ),
        )

    private fun fixture(selection: PhysicalDeviceSelection, platform: PlatformAssessment): DeviceCapabilityProfile =
        PhysicalSelectionRecord(selection, 1L, now).applyTo(DeviceCapabilityProfile.detected(platform))

    @Test
    fun tdSystemsRealtekAospFixtureDoesNotProveThirdPartyInputAccess() {
        val p = fixture(PhysicalDeviceSelection.TELEVISION,
            fixturePlatform(PlatformClassification.AOSP_NON_CERTIFIED,
                "TDSystems K58DLJ12US, Realtek, Android 9, Zeasn, as specified by project"))
        assertEquals(PhysicalDeviceKind.TELEVISION, p.physicalDeviceKindAt(now))
        assertEquals(PlatformClassification.AOSP_NON_CERTIFIED, p.platformAt(now).classification)
        for (capability in listOf(DeviceCapability.HDMI_INPUT, DeviceCapability.AV_INPUT,
            DeviceCapability.DVB_TUNER, DeviceCapability.ANALOG_TUNER)) {
            assertEquals(CapabilityStatus.UNKNOWN, p.capabilityAt(capability, now).status)
        }
        assertEquals(CapabilityUiDisposition.HIDDEN, DeviceCapabilityUiPolicy.liveOption(p, now, false))
    }

    @Test
    fun xiaomiBoxFixtureDoesNotAssumeHomeDeliveryOrLive() {
        val p = fixture(PhysicalDeviceSelection.BOX_OR_HDMI_STICK,
            fixturePlatform(PlatformClassification.ANDROID_TV_CERTIFIED,
                "Xiaomi TV Box S third generation, Android 14 Google TV, as specified by project"))
        assertEquals(PhysicalDeviceKind.BOX_OR_HDMI_STICK, p.physicalDeviceKindAt(now))
        assertEquals(PlatformClassification.ANDROID_TV_CERTIFIED, p.platformAt(now).classification)
        assertFalse(p.isCapabilitySupported(DeviceCapability.HOME_KEY_DELIVERY, now))
        assertEquals(CapabilityUiDisposition.HIDDEN, DeviceCapabilityUiPolicy.liveOption(p, now, true))
    }

    @Test
    fun genericProjectorAndUnidentifiedFireTvRemainConservative() {
        val projector = fixture(PhysicalDeviceSelection.PROJECTOR, PlatformAssessment.unknown("No model or platform proof."))
        val fireTv = DeviceCapabilityProfile.unknown("Fire TV model and Fire OS version not identified.")
        assertEquals(PhysicalDeviceKind.PROJECTOR, projector.physicalDeviceKindAt(now))
        assertEquals(PhysicalDeviceKind.UNKNOWN, fireTv.physicalDeviceKindAt(now))
        for (p in listOf(projector, fireTv)) {
            assertEquals(PlatformClassification.UNKNOWN, p.platformAt(now).classification)
            for (capability in DeviceCapability.entries) {
                assertEquals(CapabilityStatus.UNKNOWN, p.capabilityAt(capability, now).status)
            }
        }
    }
}
