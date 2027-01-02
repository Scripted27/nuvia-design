package io.nuvia.design.core

/** Connection to a display sink, not the physical family of the Android host. */
enum class DisplayConnection {
    INTEGRATED, DIRECT, TRANSITIVE, UNKNOWN,
}

/** The maximum scope of an observation, even if the underlying API is reliable. */
enum class DeviceSignalBoundary {
    PLATFORM_CATEGORY_ONLY,
    TOPOLOGY_ONLY,
    EXPOSED_CAPABILITY_ONLY,
    RESTRICTED_OBSERVATION_ONLY,
    PACKAGE_HINT_ONLY,
}

enum class DeviceSignalProvenance(val boundary: DeviceSignalBoundary) {
    CDD_CATEGORY(DeviceSignalBoundary.PLATFORM_CATEGORY_ONLY),
    LEANBACK_FEATURE(DeviceSignalBoundary.PLATFORM_CATEGORY_ONLY),
    DISPLAY_CONNECTION(DeviceSignalBoundary.TOPOLOGY_ONLY),
    DISPLAY_NAME(DeviceSignalBoundary.TOPOLOGY_ONLY),
    DISPLAY_EDID(DeviceSignalBoundary.TOPOLOGY_ONLY),
    TV_INPUT_FRAMEWORK(DeviceSignalBoundary.EXPOSED_CAPABILITY_ONLY),
    HDMI_CEC(DeviceSignalBoundary.RESTRICTED_OBSERVATION_ONLY),
    PACKAGE_PRESENCE(DeviceSignalBoundary.PACKAGE_HINT_ONLY),
}

/**
 * Optional display descriptors are retained as hints only. Prefer a digest of
 * EDID over raw data; neither the display name nor its ID identifies host family.
 */
data class DisplayConnectionHint(
    val connection: DisplayConnection,
    val displayName: String? = null,
    val edidSha256: String? = null,
    val observedAtEpochMillis: Long,
) {
    init {
        require(observedAtEpochMillis >= 0L)
        require(displayName == null || displayName.isNotBlank())
        require(edidSha256 == null || edidSha256.matches(Regex("[0-9a-fA-F]{64}")))
    }

    /** Even an integrated display could be a TV, projector or another device. */
    fun physicalDetection(): PhysicalDeviceDetection = PhysicalDeviceDetection.unknown(
        "A display connection is a topology hint, not proof of the physical host family.",
        CapabilityEvidence(
            source = CapabilityEvidenceSource.SYSTEM_API,
            description = "Display sink connection: ${connection.name}.",
            scope = CapabilityEvidenceScope.SESSION,
            observedAtEpochMillis = observedAtEpochMillis,
        ),
    )
}
