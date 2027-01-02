package io.nuvia.design.core

/** Identity of a diagnostic for one confirmed selection and one topology generation. */
data class DeviceDiagnosticToken(
    val selectionRevision: Long,
    val topologyGeneration: Long,
    val observationSequence: Long,
) {
    init {
        require(selectionRevision > 0L)
        require(topologyGeneration >= 0L)
        require(observationSequence > 0L)
    }
}

/** A discovered entry is not a validated, playable Live source. */
data class DiagnosticTvInput(
    val id: String,
    val label: String?,
    val platformType: Int,
    val platformState: Int?,
) {
    init {
        require(id.isNotBlank())
        require(label == null || label.isNotBlank())
    }
}

/** Successful enumeration is independent of permission to tune or open any input. */
data class TvInputDiagnosticCatalog(
    val status: CapabilityStatus,
    val inputs: List<DiagnosticTvInput>,
    val reason: String,
) {
    init {
        require(reason.isNotBlank())
        require(status == CapabilityStatus.SUPPORTED || inputs.isEmpty())
        require(inputs.map { it.id }.distinct().size == inputs.size)
    }
}

/** Diagnostic data remains local to the host. No inferred device family or certification. */
class DeviceDiagnosticReport(
    val token: DeviceDiagnosticToken,
    val profile: DeviceCapabilityProfile,
    val collectedAtEpochMillis: Long,
    val buildLabel: String,
    val leanbackHint: Boolean?,
    displayHints: List<DisplayConnectionHint>,
    val resolvedHomePackage: String?,
    tvInputs: TvInputDiagnosticCatalog,
    val oemMenuAccess: CapabilityStatus,
) {
    val displayHints: List<DisplayConnectionHint> = displayHints.toList()
    val tvInputs: TvInputDiagnosticCatalog = tvInputs.copy(inputs = tvInputs.inputs.toList())

    init {
        require(collectedAtEpochMillis >= 0L)
        require(buildLabel.isNotBlank())
        require(resolvedHomePackage == null || resolvedHomePackage.isNotBlank())
        require(profile.physicalDeviceSelectionEvidence?.source == CapabilityEvidenceSource.USER_SELECTION)
    }
}

/**
 * Optional profile-specific controls cannot be exposed before the diagnostic
 * for the current confirmed selection/generation is prepared and acknowledged.
 * After hotplug an old report cannot authorize actions, even if acknowledged.
 */
class DeviceBootstrapGate {
    private var report: DeviceDiagnosticReport? = null
    private var acknowledged: DeviceDiagnosticToken? = null

    fun prepare(report: DeviceDiagnosticReport) {
        this.report = report
        acknowledged = null
    }

    fun acknowledge(token: DeviceDiagnosticToken): Boolean {
        if (report?.token != token) return false
        acknowledged = token
        return true
    }

    fun invalidate() {
        report = null
        acknowledged = null
    }

    fun ready(currentTopologyGeneration: Long): Boolean {
        val current = report ?: return false
        return current.token == acknowledged && current.token.topologyGeneration == currentTopologyGeneration
    }

    fun control(
        capability: DeviceCapability,
        nowEpochMillis: Long,
        currentTopologyGeneration: Long,
        explicitlyRequested: Boolean = false,
    ): CapabilityUiDisposition =
        if (ready(currentTopologyGeneration)) {
            DeviceCapabilityUiPolicy.control(requireNotNull(report).profile, capability, nowEpochMillis, explicitlyRequested)
        } else CapabilityUiDisposition.HIDDEN

    fun liveOption(
        nowEpochMillis: Long,
        currentTopologyGeneration: Long,
        hasValidatedUsableSource: Boolean,
    ): CapabilityUiDisposition =
        if (ready(currentTopologyGeneration)) {
            DeviceCapabilityUiPolicy.liveOption(requireNotNull(report).profile, nowEpochMillis, hasValidatedUsableSource)
        } else CapabilityUiDisposition.HIDDEN
}
