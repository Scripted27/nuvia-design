package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class DeviceDiagnosticBootstrapTest {
    private val now = 1_000L
    private fun report(revision: Long = 1L, generation: Long = 0L, sequence: Long = 1L): DeviceDiagnosticReport {
        val selection = PhysicalSelectionRecord(PhysicalDeviceSelection.TELEVISION, revision, now)
        val evidence = CapabilityEvidence(CapabilityEvidenceSource.SYSTEM_API, "Synthetic HDMI proof.",
            CapabilityEvidenceScope.SESSION, now)
        val profile = selection.applyTo(DeviceCapabilityProfile.detected(
            PlatformAssessment.unknown("No certification proof."),
            capabilities = mapOf(DeviceCapability.HDMI_INPUT to CapabilityAssessment(CapabilityStatus.SUPPORTED, evidence)),
        ))
        return DeviceDiagnosticReport(
            DeviceDiagnosticToken(revision, generation, sequence), profile, now, "Synthetic build",
            true, emptyList(), null,
            TvInputDiagnosticCatalog(CapabilityStatus.UNKNOWN, emptyList(), "Access unknown."),
            CapabilityStatus.UNKNOWN,
        )
    }

    @Test
    fun bootstrapMustPrepareAndAcknowledgeExactDiagnosticBeforeControls() {
        val gate = DeviceBootstrapGate()
        val r = report()
        assertFalse(gate.acknowledge(r.token))
        assertEquals(CapabilityUiDisposition.HIDDEN, gate.control(DeviceCapability.HDMI_INPUT, now, 0))
        gate.prepare(r)
        assertFalse(gate.ready(0))
        assertEquals(CapabilityUiDisposition.HIDDEN, gate.liveOption(now, 0, true))
        assertTrue(gate.acknowledge(r.token))
        assertTrue(gate.ready(0))
        assertEquals(CapabilityUiDisposition.ACTION_AVAILABLE, gate.control(DeviceCapability.HDMI_INPUT, now, 0))
        assertEquals(CapabilityUiDisposition.ACTION_AVAILABLE, gate.liveOption(now, 0, true))
    }

    @Test
    fun topologyChangeAndNewSelectionRejectOldAcknowledgement() {
        val gate = DeviceBootstrapGate()
        val old = report()
        gate.prepare(old)
        assertTrue(gate.acknowledge(old.token))
        assertFalse(gate.ready(1))
        assertEquals(CapabilityUiDisposition.HIDDEN, gate.liveOption(now, 1, true))
        val next = report(revision = 2L, generation = 1L, sequence = 2L)
        gate.prepare(next)
        assertFalse(gate.acknowledge(old.token))
        assertFalse(gate.ready(1))
        assertTrue(gate.acknowledge(next.token))
        assertTrue(gate.ready(1))
        gate.invalidate()
        assertFalse(gate.ready(1))
    }

    @Test
    fun diagnosticCatalogDoesNotMakeAnUnverifiedInputUsable() {
        val r = report()
        val gate = DeviceBootstrapGate()
        val catalog = TvInputDiagnosticCatalog(CapabilityStatus.SUPPORTED,
            listOf(DiagnosticTvInput("fixture-input", "HDMI", 1007, null)), "Enumeration only.")
        assertEquals(1, catalog.inputs.size)
        assertFailsWith<IllegalArgumentException> {
            TvInputDiagnosticCatalog(CapabilityStatus.UNKNOWN, catalog.inputs, "Not proven.")
        }
        gate.prepare(r)
        gate.acknowledge(r.token)
        assertEquals(CapabilityUiDisposition.HIDDEN, gate.liveOption(now, 0, false))
    }

    @Test
    fun homeRoleProofDoesNotProveDeliveryOrSystemPriority() {
        val roleOnly = CapabilityEvidence(CapabilityEvidenceSource.SYSTEM_API, "Role held in synthetic probe.",
            CapabilityEvidenceScope.SESSION, now)
        val p = DeviceCapabilityProfile.detected(PlatformAssessment.unknown("No proof."),
            capabilities = mapOf(DeviceCapability.HOME_ROLE_ASSIGNED to CapabilityAssessment(CapabilityStatus.SUPPORTED, roleOnly)))
        assertEquals(CapabilityStatus.SUPPORTED, p.capabilityAt(DeviceCapability.HOME_ROLE_ASSIGNED, now).status)
        assertEquals(CapabilityStatus.UNKNOWN, p.capabilityAt(DeviceCapability.HOME_KEY_DELIVERY, now).status)
        assertEquals(CapabilityStatus.UNKNOWN, p.capabilityAt(DeviceCapability.SYSTEM_LAUNCHER_PRIORITY, now).status)
    }
}
