package io.nuvia.design.core

/** A disposition, not an authorization to invoke an Android or OEM API. */
enum class CapabilityUiDisposition {
    ACTION_AVAILABLE,
    UNAVAILABLE_EXPLANATION,
    HIDDEN,
}

/**
 * Shared policy for relevant optional controls. Callers must supply the current
 * effective profile/time, not a stale raw assessment or a package hint.
 */
object DeviceCapabilityUiPolicy {
    fun control(
        profile: DeviceCapabilityProfile,
        capability: DeviceCapability,
        nowEpochMillis: Long,
        explicitlyRequested: Boolean = false,
    ): CapabilityUiDisposition {
        val kind = profile.physicalDeviceKindAt(nowEpochMillis)
        val relevant = when (capability) {
            DeviceCapability.HDMI_INPUT, DeviceCapability.AV_INPUT ->
                kind == PhysicalDeviceKind.TELEVISION || kind == PhysicalDeviceKind.PROJECTOR
            DeviceCapability.DVB_TUNER, DeviceCapability.ANALOG_TUNER ->
                kind == PhysicalDeviceKind.TELEVISION || kind == PhysicalDeviceKind.OPERATOR_STB
            DeviceCapability.NETWORK_STREAM,
            DeviceCapability.HOME_KEY_DELIVERY,
            DeviceCapability.HOME_ROLE_ASSIGNED,
            DeviceCapability.HOME_ACTIVITY_RESOLVED,
            DeviceCapability.SYSTEM_LAUNCHER_PRIORITY -> true
        }
        if (!relevant) return CapabilityUiDisposition.HIDDEN
        return when (profile.capabilityAt(capability, nowEpochMillis).status) {
            CapabilityStatus.SUPPORTED -> CapabilityUiDisposition.ACTION_AVAILABLE
            CapabilityStatus.UNAVAILABLE, CapabilityStatus.UNKNOWN ->
                if (explicitlyRequested) CapabilityUiDisposition.UNAVAILABLE_EXPLANATION
                else CapabilityUiDisposition.HIDDEN
        }
    }

    /**
     * Live is stricter than a generic optional control: the host must already
     * have a validated, currently usable source, not just a supported API.
     * BOX and UNKNOWN never surface Live, even if a stale source is reported.
     */
    fun liveOption(
        profile: DeviceCapabilityProfile,
        nowEpochMillis: Long,
        hasValidatedUsableSource: Boolean,
    ): CapabilityUiDisposition {
        val kind = profile.physicalDeviceKindAt(nowEpochMillis)
        val relevant = kind == PhysicalDeviceKind.TELEVISION ||
            kind == PhysicalDeviceKind.PROJECTOR || kind == PhysicalDeviceKind.OPERATOR_STB
        return if (relevant && hasValidatedUsableSource) CapabilityUiDisposition.ACTION_AVAILABLE
        else CapabilityUiDisposition.HIDDEN
    }
}
