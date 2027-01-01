package io.nuvia.design.core

import java.util.Collections
import java.util.LinkedHashMap

/** Whether a capability has been proven, disproven, or remains unverified. */
enum class CapabilityStatus {
    SUPPORTED,
    UNAVAILABLE,
    UNKNOWN,
}

/** Platform families are deliberately distinct from product names and launcher packages. */
enum class PlatformClassification {
    ANDROID_TV_CERTIFIED,
    AOSP_NON_CERTIFIED,
    FIRE_OS,
    OPERATOR_TV,
    UNKNOWN,
}

/** Exact physical families are a user choice or a provider/physical-test proof, never a package guess. */
enum class PhysicalDeviceKind {
    BOX_OR_HDMI_STICK,
    TELEVISION,
    OPERATOR_STB,
    PROJECTOR,
    UNKNOWN,
}

/** First-run preference. AUTOMATIC does not authorize guessing an unknown physical family. */
enum class PhysicalDeviceSelection {
    AUTOMATIC,
    BOX_OR_HDMI_STICK,
    TELEVISION,
    OPERATOR_STB,
    PROJECTOR,
}

/**
 * Physical-family detection is deliberately stricter than platform detection:
 * public Android APIs do not reliably distinguish boxes, integrated TVs,
 * operator STBs and projectors. Known values therefore require provider or
 * reproducible physical-test evidence.
 */
data class PhysicalDeviceDetection(
    val kind: PhysicalDeviceKind,
    val evidence: CapabilityEvidence? = null,
    val reason: String? = null,
) {
    init {
        if (kind == PhysicalDeviceKind.UNKNOWN) {
            require(!reason.isNullOrBlank()) { "Unknown physical device kind requires a reason." }
        } else {
            require(evidence != null) { "Known physical device kind requires evidence." }
            require(
                evidence.source == CapabilityEvidenceSource.PROVIDER_CONFIRMED ||
                    evidence.source == CapabilityEvidenceSource.PHYSICAL_TEST,
            ) { "Physical family requires provider confirmation or a reproducible physical test." }
        }
    }

    fun effectiveAt(nowEpochMillis: Long): PhysicalDeviceDetection {
        if (kind == PhysicalDeviceKind.UNKNOWN) return this
        val observed = requireNotNull(evidence)
        val invalidity = observed.invalidityReasonAt(nowEpochMillis) ?: return this
        return unknown(invalidity, observed)
    }

    companion object {
        fun unknown(
            reason: String,
            evidence: CapabilityEvidence? = null,
        ): PhysicalDeviceDetection = PhysicalDeviceDetection(
            kind = PhysicalDeviceKind.UNKNOWN,
            evidence = evidence,
            reason = reason,
        )
    }
}

/** Optional platform capabilities understood by the host and the TV UI. */
enum class DeviceCapability {
    HDMI_INPUT,
    AV_INPUT,
    DVB_TUNER,
    ANALOG_TUNER,
    NETWORK_STREAM,
    HOME_KEY_DELIVERY,
    HOME_ROLE_ASSIGNED,
    HOME_ACTIVITY_RESOLVED,
    SYSTEM_LAUNCHER_PRIORITY,
}

/** Provenance is part of the evidence; package presence is only a hint, never proof. */
enum class CapabilityEvidenceSource {
    SYSTEM_API,
    PROVIDER_CONFIRMED,
    PHYSICAL_TEST,
    PACKAGE_HINT,
    USER_SELECTION,
    MANUAL_OVERRIDE,
}

/** Scope describes how broadly an observation can be reused. */
enum class CapabilityEvidenceScope {
    DEVICE,
    BUILD,
    SESSION,
    USER_CONFIGURATION,
}

/**
 * Platform-neutral evidence attached to a capability or platform assessment.
 *
 * Timestamps are supplied by the host so engine-core does not depend on a clock,
 * Android APIs, package managers, or device-specific services.
 */
data class CapabilityEvidence(
    val source: CapabilityEvidenceSource,
    val description: String,
    val scope: CapabilityEvidenceScope,
    val observedAtEpochMillis: Long,
    val validUntilEpochMillis: Long? = null,
    val deviceReference: String? = null,
    val buildReference: String? = null,
    val reference: String? = null,
) {
    init {
        require(description.isNotBlank()) { "Evidence description must not be blank." }
        require(observedAtEpochMillis >= 0L) { "Evidence observation time must not be negative." }
        require(validUntilEpochMillis == null || validUntilEpochMillis >= observedAtEpochMillis) {
            "Evidence expiry must not precede its observation time."
        }
        require(deviceReference == null || deviceReference.isNotBlank()) {
            "Device reference must be null or non-blank."
        }
        require(buildReference == null || buildReference.isNotBlank()) {
            "Build reference must be null or non-blank."
        }
        require(reference == null || reference.isNotBlank()) {
            "Evidence reference must be null or non-blank."
        }
    }

    fun isValidAt(nowEpochMillis: Long): Boolean =
        nowEpochMillis >= observedAtEpochMillis &&
            (validUntilEpochMillis == null || nowEpochMillis <= validUntilEpochMillis)

    internal fun invalidityReasonAt(nowEpochMillis: Long): String? = when {
        nowEpochMillis < observedAtEpochMillis -> "Evidence is not valid yet."
        validUntilEpochMillis != null && nowEpochMillis > validUntilEpochMillis ->
            "Evidence expired at $validUntilEpochMillis."
        else -> null
    }
}

/** An observed status. UNKNOWN must carry a reason; hints may explain UNKNOWN only. */
data class CapabilityAssessment(
    val status: CapabilityStatus,
    val evidence: CapabilityEvidence? = null,
    val reason: String? = null,
) {
    init {
        if (status == CapabilityStatus.UNKNOWN) {
            require(!reason.isNullOrBlank()) { "Unknown capability status requires a reason." }
        } else {
            require(evidence != null) { "Supported/unavailable capability status requires evidence." }
            require(
                evidence.source != CapabilityEvidenceSource.PACKAGE_HINT &&
                    evidence.source != CapabilityEvidenceSource.USER_SELECTION,
            ) { "Package hints and user selections cannot prove capability availability." }
        }
    }

    fun effectiveAt(nowEpochMillis: Long): CapabilityAssessment {
        if (status == CapabilityStatus.UNKNOWN) return this
        val observed = requireNotNull(evidence)
        val invalidity = observed.invalidityReasonAt(nowEpochMillis) ?: return this
        return unknown(invalidity, observed)
    }

    companion object {
        fun unknown(
            reason: String,
            evidence: CapabilityEvidence? = null,
        ): CapabilityAssessment = CapabilityAssessment(
            status = CapabilityStatus.UNKNOWN,
            evidence = evidence,
            reason = reason,
        )
    }
}

/** A detected platform family. UNKNOWN is explicit and never inferred from a package hint. */
data class PlatformAssessment(
    val classification: PlatformClassification,
    val evidence: CapabilityEvidence? = null,
    val reason: String? = null,
) {
    init {
        if (classification == PlatformClassification.UNKNOWN) {
            require(!reason.isNullOrBlank()) { "Unknown platform classification requires a reason." }
        } else {
            require(evidence != null) { "Known platform classification requires evidence." }
            require(evidence.source != CapabilityEvidenceSource.PACKAGE_HINT) {
                "Package presence cannot establish a platform classification."
            }
        }
    }

    fun effectiveAt(nowEpochMillis: Long): PlatformAssessment {
        if (classification == PlatformClassification.UNKNOWN) return this
        val observed = requireNotNull(evidence)
        val invalidity = observed.invalidityReasonAt(nowEpochMillis) ?: return this
        return unknown(invalidity, observed)
    }

    companion object {
        fun unknown(
            reason: String,
            evidence: CapabilityEvidence? = null,
        ): PlatformAssessment = PlatformAssessment(
            classification = PlatformClassification.UNKNOWN,
            evidence = evidence,
            reason = reason,
        )
    }
}

/** A user-confirmed or manually validated capability override. */
data class CapabilityOverride(
    val status: CapabilityStatus,
    val reason: String,
    val evidence: CapabilityEvidence,
) {
    init {
        require(status != CapabilityStatus.UNKNOWN) { "Use clearCapabilityOverride to restore UNKNOWN." }
        require(reason.isNotBlank()) { "Override reason must not be blank." }
        require(evidence.source == CapabilityEvidenceSource.MANUAL_OVERRIDE) {
            "Capability overrides require MANUAL_OVERRIDE evidence."
        }
    }

    internal fun asAssessment(): CapabilityAssessment =
        CapabilityAssessment(status = status, evidence = evidence, reason = reason)
}

/** A user-confirmed platform classification; the detected classification is retained separately. */
data class PlatformOverride(
    val classification: PlatformClassification,
    val reason: String,
    val evidence: CapabilityEvidence,
) {
    init {
        require(classification != PlatformClassification.UNKNOWN) {
            "Use clearPlatformOverride to restore UNKNOWN."
        }
        require(reason.isNotBlank()) { "Override reason must not be blank." }
        require(
            evidence.source == CapabilityEvidenceSource.USER_SELECTION ||
                evidence.source == CapabilityEvidenceSource.MANUAL_OVERRIDE,
        ) { "Platform overrides require user-selection or manual-override evidence." }
    }

    internal fun asAssessment(): PlatformAssessment =
        PlatformAssessment(classification = classification, evidence = evidence, reason = reason)
}

/**
 * Immutable, versioned snapshot of platform and device capabilities.
 *
 * Detected observations and manual overrides are stored independently. Applying
 * an override creates a new snapshot and never overwrites the original evidence.
 * Optional features must check [capabilityAt]; UNKNOWN and expired evidence do
 * not enable them.
 */
class DeviceCapabilityProfile private constructor(
    val version: Long,
    val detectedPlatform: PlatformAssessment,
    val detectedPhysicalDevice: PhysicalDeviceDetection,
    val physicalDeviceSelection: PhysicalDeviceSelection,
    val physicalDeviceSelectionEvidence: CapabilityEvidence?,
    detectedCapabilities: Map<DeviceCapability, CapabilityAssessment>,
    capabilityOverrides: Map<DeviceCapability, CapabilityOverride>,
    val platformOverride: PlatformOverride?,
) {
    val detectedCapabilities: Map<DeviceCapability, CapabilityAssessment> =
        immutableMap(detectedCapabilities)
    val capabilityOverrides: Map<DeviceCapability, CapabilityOverride> =
        immutableMap(capabilityOverrides)

    init {
        require(version >= 0L) { "Profile version must not be negative." }
        require(
            physicalDeviceSelection == PhysicalDeviceSelection.AUTOMATIC ||
                physicalDeviceSelectionEvidence?.source == CapabilityEvidenceSource.USER_SELECTION ||
                physicalDeviceSelectionEvidence?.source == CapabilityEvidenceSource.MANUAL_OVERRIDE,
        ) { "A non-automatic physical-device selection requires explicit user evidence." }
        require(
            physicalDeviceSelection == PhysicalDeviceSelection.AUTOMATIC ||
                physicalDeviceSelectionEvidence != null,
        ) { "A non-automatic physical-device selection requires evidence." }
        require(
            detectedPlatform.evidence?.source != CapabilityEvidenceSource.PACKAGE_HINT ||
                detectedPlatform.classification == PlatformClassification.UNKNOWN,
        ) { "Package hints may only leave platform classification UNKNOWN." }
        require(
            detectedPlatform.evidence?.source != CapabilityEvidenceSource.USER_SELECTION ||
                detectedPlatform.classification == PlatformClassification.UNKNOWN,
        ) { "User selection belongs in a platform override, not detected evidence." }
    }

    /** Effective platform classification at the supplied host time. */
    fun platformAt(nowEpochMillis: Long): PlatformAssessment {
        val override = platformOverride
        if (override != null && override.evidence.isValidAt(nowEpochMillis)) {
            return override.asAssessment()
        }
        return detectedPlatform.effectiveAt(nowEpochMillis)
    }

    /**
     * Resolves the selected physical family. Explicit user choice wins; AUTOMATIC
     * only uses a still-valid provider/physical-test classification.
     */
    fun physicalDeviceKindAt(nowEpochMillis: Long): PhysicalDeviceKind {
        val selected = when (physicalDeviceSelection) {
            PhysicalDeviceSelection.AUTOMATIC -> PhysicalDeviceKind.UNKNOWN
            PhysicalDeviceSelection.BOX_OR_HDMI_STICK -> PhysicalDeviceKind.BOX_OR_HDMI_STICK
            PhysicalDeviceSelection.TELEVISION -> PhysicalDeviceKind.TELEVISION
            PhysicalDeviceSelection.OPERATOR_STB -> PhysicalDeviceKind.OPERATOR_STB
            PhysicalDeviceSelection.PROJECTOR -> PhysicalDeviceKind.PROJECTOR
        }
        if (selected != PhysicalDeviceKind.UNKNOWN &&
            physicalDeviceSelectionEvidence?.isValidAt(nowEpochMillis) == true
        ) return selected
        if (physicalDeviceSelection != PhysicalDeviceSelection.AUTOMATIC) {
            return PhysicalDeviceKind.UNKNOWN
        }
        return detectedPhysicalDevice.effectiveAt(nowEpochMillis).kind
    }

    /** Returns a new immutable profile carrying the user's first-run/settings choice. */
    fun withPhysicalDeviceSelection(
        selection: PhysicalDeviceSelection,
        evidence: CapabilityEvidence,
    ): DeviceCapabilityProfile {
        require(
            evidence.source == CapabilityEvidenceSource.USER_SELECTION ||
                evidence.source == CapabilityEvidenceSource.MANUAL_OVERRIDE,
        ) { "Physical-device selection requires explicit user-selection evidence." }
        return nextVersion(
            detectedPlatform = detectedPlatform,
            detectedPhysicalDevice = detectedPhysicalDevice,
            physicalDeviceSelection = selection,
            physicalDeviceSelectionEvidence = evidence,
            detectedCapabilities = detectedCapabilities,
            capabilityOverrides = capabilityOverrides,
            platformOverride = platformOverride,
        )
    }

    /** Reset to AUTOMATIC; the original detection evidence remains untouched. */
    fun clearPhysicalDeviceSelection(): DeviceCapabilityProfile {
        if (physicalDeviceSelection == PhysicalDeviceSelection.AUTOMATIC &&
            physicalDeviceSelectionEvidence == null
        ) return this
        return nextVersion(
            detectedPlatform = detectedPlatform,
            detectedPhysicalDevice = detectedPhysicalDevice,
            physicalDeviceSelection = PhysicalDeviceSelection.AUTOMATIC,
            physicalDeviceSelectionEvidence = null,
            detectedCapabilities = detectedCapabilities,
            capabilityOverrides = capabilityOverrides,
            platformOverride = platformOverride,
        )
    }

    /** Effective capability assessment; absent, unknown, and expired observations stay disabled. */
    fun capabilityAt(
        capability: DeviceCapability,
        nowEpochMillis: Long,
    ): CapabilityAssessment {
        val override = capabilityOverrides[capability]
        if (override != null && override.evidence.isValidAt(nowEpochMillis)) {
            return override.asAssessment()
        }
        return (detectedCapabilities[capability]
            ?: CapabilityAssessment.unknown("No evidence recorded for $capability."))
            .effectiveAt(nowEpochMillis)
    }

    fun isCapabilitySupported(
        capability: DeviceCapability,
        nowEpochMillis: Long,
    ): Boolean = capabilityAt(capability, nowEpochMillis).status == CapabilityStatus.SUPPORTED

    /** Returns a new version while retaining all detected observations. */
    fun withCapabilityOverride(
        capability: DeviceCapability,
        status: CapabilityStatus,
        reason: String,
        evidence: CapabilityEvidence,
    ): DeviceCapabilityProfile {
        val updated = LinkedHashMap(capabilityOverrides)
        updated[capability] = CapabilityOverride(status, reason, evidence)
        return nextVersion(
            detectedPlatform = detectedPlatform,
            detectedPhysicalDevice = detectedPhysicalDevice,
            physicalDeviceSelection = physicalDeviceSelection,
            physicalDeviceSelectionEvidence = physicalDeviceSelectionEvidence,
            detectedCapabilities = detectedCapabilities,
            capabilityOverrides = updated,
            platformOverride = platformOverride,
        )
    }

    /** Removing an absent override is a no-op; removing an existing one creates a new version. */
    fun clearCapabilityOverride(capability: DeviceCapability): DeviceCapabilityProfile {
        if (capability !in capabilityOverrides) return this
        val updated = LinkedHashMap(capabilityOverrides)
        updated.remove(capability)
        return nextVersion(
            detectedPlatform = detectedPlatform,
            detectedPhysicalDevice = detectedPhysicalDevice,
            physicalDeviceSelection = physicalDeviceSelection,
            physicalDeviceSelectionEvidence = physicalDeviceSelectionEvidence,
            detectedCapabilities = detectedCapabilities,
            capabilityOverrides = updated,
            platformOverride = platformOverride,
        )
    }

    fun withPlatformOverride(
        classification: PlatformClassification,
        reason: String,
        evidence: CapabilityEvidence,
    ): DeviceCapabilityProfile = nextVersion(
        detectedPlatform = detectedPlatform,
        detectedPhysicalDevice = detectedPhysicalDevice,
        physicalDeviceSelection = physicalDeviceSelection,
        physicalDeviceSelectionEvidence = physicalDeviceSelectionEvidence,
        detectedCapabilities = detectedCapabilities,
        capabilityOverrides = capabilityOverrides,
        platformOverride = PlatformOverride(classification, reason, evidence),
    )

    fun clearPlatformOverride(): DeviceCapabilityProfile {
        if (platformOverride == null) return this
        return nextVersion(
            detectedPlatform = detectedPlatform,
            detectedPhysicalDevice = detectedPhysicalDevice,
            physicalDeviceSelection = physicalDeviceSelection,
            physicalDeviceSelectionEvidence = physicalDeviceSelectionEvidence,
            detectedCapabilities = detectedCapabilities,
            capabilityOverrides = capabilityOverrides,
            platformOverride = null,
        )
    }

    private fun nextVersion(
        detectedPlatform: PlatformAssessment,
        detectedPhysicalDevice: PhysicalDeviceDetection,
        physicalDeviceSelection: PhysicalDeviceSelection,
        physicalDeviceSelectionEvidence: CapabilityEvidence?,
        detectedCapabilities: Map<DeviceCapability, CapabilityAssessment>,
        capabilityOverrides: Map<DeviceCapability, CapabilityOverride>,
        platformOverride: PlatformOverride?,
    ): DeviceCapabilityProfile {
        check(version < Long.MAX_VALUE) { "Profile version cannot be incremented further." }
        return DeviceCapabilityProfile(
            version = version + 1L,
            detectedPlatform = detectedPlatform,
            detectedPhysicalDevice = detectedPhysicalDevice,
            physicalDeviceSelection = physicalDeviceSelection,
            physicalDeviceSelectionEvidence = physicalDeviceSelectionEvidence,
            detectedCapabilities = detectedCapabilities,
            capabilityOverrides = capabilityOverrides,
            platformOverride = platformOverride,
        )
    }

    override fun equals(other: Any?): Boolean =
        other is DeviceCapabilityProfile &&
            version == other.version &&
            detectedPlatform == other.detectedPlatform &&
            detectedPhysicalDevice == other.detectedPhysicalDevice &&
            physicalDeviceSelection == other.physicalDeviceSelection &&
            physicalDeviceSelectionEvidence == other.physicalDeviceSelectionEvidence &&
            detectedCapabilities == other.detectedCapabilities &&
            capabilityOverrides == other.capabilityOverrides &&
            platformOverride == other.platformOverride

    override fun hashCode(): Int {
        var result = version.hashCode()
        result = 31 * result + detectedPlatform.hashCode()
        result = 31 * result + detectedPhysicalDevice.hashCode()
        result = 31 * result + physicalDeviceSelection.hashCode()
        result = 31 * result + (physicalDeviceSelectionEvidence?.hashCode() ?: 0)
        result = 31 * result + detectedCapabilities.hashCode()
        result = 31 * result + capabilityOverrides.hashCode()
        result = 31 * result + (platformOverride?.hashCode() ?: 0)
        return result
    }

    override fun toString(): String =
        "DeviceCapabilityProfile(version=$version, detectedPlatform=$detectedPlatform, " +
            "detectedPhysicalDevice=$detectedPhysicalDevice, physicalDeviceSelection=$physicalDeviceSelection, " +
            "detectedCapabilities=$detectedCapabilities, capabilityOverrides=$capabilityOverrides, " +
            "platformOverride=$platformOverride)"

    companion object {
        /** Creates the initial conservative profile: no optional capability is enabled. */
        fun unknown(
            reason: String = "No reliable platform or capability evidence has been confirmed.",
            version: Long = 0L,
        ): DeviceCapabilityProfile = detected(
            platform = PlatformAssessment.unknown(reason),
            version = version,
        )

        /** Creates a detected snapshot; incoming maps are defensively copied. */
        fun detected(
            platform: PlatformAssessment,
            physicalDevice: PhysicalDeviceDetection = PhysicalDeviceDetection.unknown(
                "No exact physical-family API proof is available.",
            ),
            physicalDeviceSelection: PhysicalDeviceSelection = PhysicalDeviceSelection.AUTOMATIC,
            physicalDeviceSelectionEvidence: CapabilityEvidence? = null,
            capabilities: Map<DeviceCapability, CapabilityAssessment> = emptyMap(),
            version: Long = 0L,
        ): DeviceCapabilityProfile {
            require(version >= 0L) { "Profile version must not be negative." }
            return DeviceCapabilityProfile(
                version = version,
                detectedPlatform = platform,
                detectedPhysicalDevice = physicalDevice,
                physicalDeviceSelection = physicalDeviceSelection,
                physicalDeviceSelectionEvidence = physicalDeviceSelectionEvidence,
                detectedCapabilities = capabilities,
                capabilityOverrides = emptyMap(),
                platformOverride = null,
            )
        }

        private fun <K, V> immutableMap(source: Map<K, V>): Map<K, V> =
            Collections.unmodifiableMap(LinkedHashMap(source))
    }
}
