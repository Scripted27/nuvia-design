package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceCapabilityUiPolicyTest {
    private val now = 1_000L
    private fun evidence(validUntil: Long? = null) = CapabilityEvidence(
        source = CapabilityEvidenceSource.SYSTEM_API,
        description = "Synthetic runtime observation for policy test only.",
        scope = CapabilityEvidenceScope.SESSION,
        observedAtEpochMillis = now,
        validUntilEpochMillis = validUntil,
    )

    private fun profile(
        selection: PhysicalDeviceSelection,
        capability: DeviceCapability,
        status: CapabilityStatus,
        validUntil: Long? = null,
    ): DeviceCapabilityProfile {
        val assessment = if (status == CapabilityStatus.UNKNOWN) {
            CapabilityAssessment.unknown("No proof.")
        } else {
            CapabilityAssessment(status, evidence(validUntil))
        }
        val detected = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("No platform proof."),
            capabilities = mapOf(capability to assessment),
        )
        return PhysicalSelectionRecord(selection, 1L, now).applyTo(detected)
    }

    @Test
    fun relevantCapabilityUsesEffectiveProofAndExplicitRequest() {
        for (status in CapabilityStatus.entries) {
            val p = profile(PhysicalDeviceSelection.TELEVISION, DeviceCapability.HDMI_INPUT, status)
            for (requested in listOf(false, true)) {
                val expected = when (status) {
                    CapabilityStatus.SUPPORTED -> CapabilityUiDisposition.ACTION_AVAILABLE
                    else -> if (requested) CapabilityUiDisposition.UNAVAILABLE_EXPLANATION
                        else CapabilityUiDisposition.HIDDEN
                }
                assertEquals(expected, DeviceCapabilityUiPolicy.control(p, DeviceCapability.HDMI_INPUT, now, requested))
            }
        }
    }

    @Test
    fun boxAndUnknownHidePhysicalSourcesEvenIfSupportedOrRequested() {
        for (selection in listOf(PhysicalDeviceSelection.BOX_OR_HDMI_STICK, PhysicalDeviceSelection.AUTOMATIC)) {
            for (capability in listOf(DeviceCapability.HDMI_INPUT, DeviceCapability.AV_INPUT,
                DeviceCapability.DVB_TUNER, DeviceCapability.ANALOG_TUNER)) {
                for (status in CapabilityStatus.entries) {
                    val p = profile(selection, capability, status)
                    assertEquals(CapabilityUiDisposition.HIDDEN,
                        DeviceCapabilityUiPolicy.control(p, capability, now, explicitlyRequested = true))
                }
            }
        }
    }

    @Test
    fun projectorHasNoTunerMenuByDefaultAndOperatorDoesNotAssumeHdmiInput() {
        val projector = profile(PhysicalDeviceSelection.PROJECTOR, DeviceCapability.DVB_TUNER, CapabilityStatus.UNKNOWN)
        val operator = profile(PhysicalDeviceSelection.OPERATOR_STB, DeviceCapability.HDMI_INPUT, CapabilityStatus.UNKNOWN)
        assertEquals(CapabilityUiDisposition.HIDDEN,
            DeviceCapabilityUiPolicy.control(projector, DeviceCapability.DVB_TUNER, now, true))
        assertEquals(CapabilityUiDisposition.HIDDEN,
            DeviceCapabilityUiPolicy.control(operator, DeviceCapability.HDMI_INPUT, now, true))
    }

    @Test
    fun expiredCapabilityCannotKeepAnActionVisible() {
        val p = profile(PhysicalDeviceSelection.TELEVISION, DeviceCapability.HDMI_INPUT,
            CapabilityStatus.SUPPORTED, validUntil = now)
        assertEquals(CapabilityUiDisposition.ACTION_AVAILABLE,
            DeviceCapabilityUiPolicy.control(p, DeviceCapability.HDMI_INPUT, now))
        assertEquals(CapabilityUiDisposition.HIDDEN,
            DeviceCapabilityUiPolicy.control(p, DeviceCapability.HDMI_INPUT, now + 1))
        assertEquals(CapabilityUiDisposition.UNAVAILABLE_EXPLANATION,
            DeviceCapabilityUiPolicy.control(p, DeviceCapability.HDMI_INPUT, now + 1, true))
    }

    @Test
    fun liveRequiresRelevantPhysicalKindAndUsableValidatedSource() {
        for (selection in PhysicalDeviceSelection.entries) {
            val p = profile(selection, DeviceCapability.NETWORK_STREAM, CapabilityStatus.SUPPORTED)
            assertEquals(CapabilityUiDisposition.HIDDEN, DeviceCapabilityUiPolicy.liveOption(p, now, false))
            val expected = when (selection) {
                PhysicalDeviceSelection.TELEVISION, PhysicalDeviceSelection.OPERATOR_STB,
                PhysicalDeviceSelection.PROJECTOR -> CapabilityUiDisposition.ACTION_AVAILABLE
                else -> CapabilityUiDisposition.HIDDEN
            }
            assertEquals(expected, DeviceCapabilityUiPolicy.liveOption(p, now, true), selection.name)
        }
    }
}
