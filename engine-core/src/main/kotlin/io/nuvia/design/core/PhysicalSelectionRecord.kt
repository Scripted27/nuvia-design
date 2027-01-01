package io.nuvia.design.core

/**
 * Versioned, storage-independent representation of a confirmed host preference.
 * The record revision is distinct from the version of a detected profile.
 * No record means first run; an explicit AUTOMATIC is a valid saved choice.
 */
data class PhysicalSelectionRecord(
    val selection: PhysicalDeviceSelection,
    val revision: Long,
    val observedAtEpochMillis: Long,
) {
    init {
        require(revision > 0L)
        require(observedAtEpochMillis >= 0L)
    }

    fun next(selection: PhysicalDeviceSelection, nowEpochMillis: Long): PhysicalSelectionRecord {
        check(revision < Long.MAX_VALUE) { "Physical selection revision exhausted." }
        return PhysicalSelectionRecord(selection, revision + 1L, nowEpochMillis)
    }

    fun applyTo(detected: DeviceCapabilityProfile): DeviceCapabilityProfile =
        detected.withPhysicalDeviceSelection(
            selection,
            CapabilityEvidence(
                source = CapabilityEvidenceSource.USER_SELECTION,
                description = "Confirmed physical-device preference in the host.",
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
                observedAtEpochMillis = observedAtEpochMillis,
                reference = "physical-selection-revision-$revision",
            ),
        )

    /** Stable enum names, not ordinals; unknown schemas must not be overwritten. */
    fun encode(): String = "1:$revision:$observedAtEpochMillis:${selection.name}"

    companion object {
        fun decode(encoded: String): PhysicalSelectionRecord? {
            val fields = encoded.split(':')
            if (fields.size != 4 || fields[0] != "1") return null
            val revision = fields[1].toLongOrNull() ?: return null
            val observedAt = fields[2].toLongOrNull() ?: return null
            val selection = PhysicalDeviceSelection.entries.firstOrNull { it.name == fields[3] } ?: return null
            if (revision <= 0L || observedAt < 0L) return null
            return PhysicalSelectionRecord(selection, revision, observedAt)
        }
    }
}
