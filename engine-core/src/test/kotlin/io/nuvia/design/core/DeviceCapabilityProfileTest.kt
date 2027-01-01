package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DeviceCapabilityProfileTest {
    private fun evidence(
        source: CapabilityEvidenceSource = CapabilityEvidenceSource.PHYSICAL_TEST,
        scope: CapabilityEvidenceScope = CapabilityEvidenceScope.DEVICE,
        observedAt: Long = 1_000L,
        validUntil: Long? = null,
    ) = CapabilityEvidence(
        source = source,
        description = "Verified by a reproducible test.",
        scope = scope,
        observedAtEpochMillis = observedAt,
        validUntilEpochMillis = validUntil,
        deviceReference = "device-test-01",
        buildReference = "build-test-01",
    )

    @Test
    fun unknownProfileNeverEnablesAnOptionalCapability() {
        val profile = DeviceCapabilityProfile.unknown()
        assertEquals(PlatformClassification.UNKNOWN, profile.platformAt(1_000L).classification)
        DeviceCapability.entries.forEach { capability ->
            assertEquals(CapabilityStatus.UNKNOWN, profile.capabilityAt(capability, 1_000L).status)
            assertFalse(profile.isCapabilitySupported(capability, 1_000L))
        }
    }

    @Test
    fun packagePresenceRemainsAnUnknownHintAndCannotEnableAFeature() {
        val hint = evidence(source = CapabilityEvidenceSource.PACKAGE_HINT)
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform package hints are not certification proof.", hint),
            capabilities = mapOf(
                DeviceCapability.HDMI_INPUT to CapabilityAssessment.unknown(
                    "A related package exists, but an HDMI input has not been opened.",
                    hint,
                ),
            ),
        )

        assertEquals(PlatformClassification.UNKNOWN, profile.platformAt(1_000L).classification)
        assertEquals(CapabilityStatus.UNKNOWN, profile.capabilityAt(DeviceCapability.HDMI_INPUT, 1_000L).status)
        assertFalse(profile.isCapabilitySupported(DeviceCapability.HDMI_INPUT, 1_000L))
    }

    @Test
    fun supportedCapabilityRequiresNonHintEvidenceAndCurrentValidity() {
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment(
                PlatformClassification.AOSP_NON_CERTIFIED,
                evidence(source = CapabilityEvidenceSource.PHYSICAL_TEST),
            ),
            capabilities = mapOf(
                DeviceCapability.NETWORK_STREAM to CapabilityAssessment(
                    CapabilityStatus.SUPPORTED,
                    evidence = evidence(
                        source = CapabilityEvidenceSource.SYSTEM_API,
                        validUntil = 1_500L,
                    ),
                ),
            ),
        )

        assertTrue(profile.isCapabilitySupported(DeviceCapability.NETWORK_STREAM, 1_000L))
        assertEquals(
            CapabilityStatus.UNKNOWN,
            profile.capabilityAt(DeviceCapability.NETWORK_STREAM, 2_000L).status,
        )
        assertFalse(profile.isCapabilitySupported(DeviceCapability.NETWORK_STREAM, 2_000L))
    }

    @Test
    fun expiredAndNotYetValidEvidenceResolveToUnknown() {
        val expired = CapabilityAssessment(
            CapabilityStatus.SUPPORTED,
            evidence = evidence(observedAt = 100L, validUntil = 200L),
        )
        val future = CapabilityAssessment(
            CapabilityStatus.UNAVAILABLE,
            evidence = evidence(observedAt = 500L),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform not yet classified."),
            capabilities = mapOf(
                DeviceCapability.DVB_TUNER to expired,
                DeviceCapability.AV_INPUT to future,
            ),
        )

        assertEquals(CapabilityStatus.UNKNOWN, profile.capabilityAt(DeviceCapability.DVB_TUNER, 201L).status)
        assertEquals(CapabilityStatus.UNKNOWN, profile.capabilityAt(DeviceCapability.AV_INPUT, 499L).status)
    }

    @Test
    fun manualCapabilityOverrideCreatesVersionAndPreservesDetection() {
        val detected = CapabilityAssessment.unknown(
            "Package hint only; no physical input test has passed.",
            evidence(source = CapabilityEvidenceSource.PACKAGE_HINT),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform remains unclassified."),
            capabilities = mapOf(DeviceCapability.HDMI_INPUT to detected),
        )

        val overridden = profile.withCapabilityOverride(
            capability = DeviceCapability.HDMI_INPUT,
            status = CapabilityStatus.SUPPORTED,
            reason = "The user verified that this input opens and displays a signal.",
            evidence = evidence(
                source = CapabilityEvidenceSource.MANUAL_OVERRIDE,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
            ),
        )

        assertEquals(0L, profile.version)
        assertEquals(1L, overridden.version)
        assertEquals(detected, overridden.detectedCapabilities[DeviceCapability.HDMI_INPUT])
        assertEquals(CapabilityStatus.UNKNOWN, profile.capabilityAt(DeviceCapability.HDMI_INPUT, 1_001L).status)
        assertTrue(overridden.isCapabilitySupported(DeviceCapability.HDMI_INPUT, 1_001L))
    }

    @Test
    fun clearingManualOverrideRestoresDetectedValueWithoutErasingIt() {
        val detected = CapabilityAssessment.unknown(
            "No tuner has been verified.",
            evidence(source = CapabilityEvidenceSource.PACKAGE_HINT),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("No reliable platform signal."),
            capabilities = mapOf(DeviceCapability.DVB_TUNER to detected),
        )
        val overridden = profile.withCapabilityOverride(
            DeviceCapability.DVB_TUNER,
            CapabilityStatus.SUPPORTED,
            "Manual verification on this device.",
            evidence(
                source = CapabilityEvidenceSource.MANUAL_OVERRIDE,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
            ),
        )

        val restored = overridden.clearCapabilityOverride(DeviceCapability.DVB_TUNER)
        assertEquals(2L, restored.version)
        assertEquals(detected, restored.detectedCapabilities[DeviceCapability.DVB_TUNER])
        assertEquals(CapabilityStatus.UNKNOWN, restored.capabilityAt(DeviceCapability.DVB_TUNER, 1_001L).status)
        assertSame(restored, restored.clearCapabilityOverride(DeviceCapability.DVB_TUNER))
    }

    @Test
    fun expiredOverrideFallsBackToStillValidDetectedEvidence() {
        val detected = CapabilityAssessment(
            CapabilityStatus.SUPPORTED,
            evidence = evidence(source = CapabilityEvidenceSource.PHYSICAL_TEST, validUntil = 5_000L),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform not classified."),
            capabilities = mapOf(DeviceCapability.NETWORK_STREAM to detected),
        )
        val overridden = profile.withCapabilityOverride(
            DeviceCapability.NETWORK_STREAM,
            CapabilityStatus.UNAVAILABLE,
            "Temporary manual restriction.",
            evidence(
                source = CapabilityEvidenceSource.MANUAL_OVERRIDE,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
                observedAt = 1_000L,
                validUntil = 1_500L,
            ),
        )

        assertEquals(CapabilityStatus.UNAVAILABLE, overridden.capabilityAt(DeviceCapability.NETWORK_STREAM, 1_200L).status)
        assertEquals(CapabilityStatus.SUPPORTED, overridden.capabilityAt(DeviceCapability.NETWORK_STREAM, 2_000L).status)
    }

    @Test
    fun platformOverrideIsVersionedAndDoesNotReplaceDetectedClassification() {
        val detected = PlatformAssessment(
            PlatformClassification.AOSP_NON_CERTIFIED,
            evidence = evidence(source = CapabilityEvidenceSource.PHYSICAL_TEST),
        )
        val profile = DeviceCapabilityProfile.detected(platform = detected)
        val overridden = profile.withPlatformOverride(
            classification = PlatformClassification.FIRE_OS,
            reason = "The user confirmed the installed platform family.",
            evidence = evidence(
                source = CapabilityEvidenceSource.USER_SELECTION,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
            ),
        )

        assertEquals(1L, overridden.version)
        assertEquals(detected, overridden.detectedPlatform)
        assertEquals(PlatformClassification.FIRE_OS, overridden.platformAt(1_001L).classification)
        assertEquals(PlatformClassification.AOSP_NON_CERTIFIED, profile.platformAt(1_001L).classification)
        assertEquals(
            PlatformClassification.AOSP_NON_CERTIFIED,
            overridden.clearPlatformOverride().platformAt(1_001L).classification,
        )
    }

    @Test
    fun profileDefensivelyCopiesMapsAndExposesUnmodifiableSnapshots() {
        val source = linkedMapOf(
            DeviceCapability.HDMI_INPUT to CapabilityAssessment.unknown("Not verified."),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform not verified."),
            capabilities = source,
        )
        source[DeviceCapability.NETWORK_STREAM] = CapabilityAssessment.unknown("Added after snapshot.")

        assertFalse(DeviceCapability.NETWORK_STREAM in profile.detectedCapabilities)
        @Suppress("UNCHECKED_CAST")
        val exposed = profile.detectedCapabilities as MutableMap<DeviceCapability, CapabilityAssessment>
        assertFailsWith<UnsupportedOperationException> {
            exposed[DeviceCapability.NETWORK_STREAM] = CapabilityAssessment.unknown("Mutation must fail.")
        }
    }

    @Test
    fun invalidEvidenceAndUnprovenSupportedStatesAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            evidence(observedAt = 2_000L, validUntil = 1_000L)
        }
        assertFailsWith<IllegalArgumentException> {
            CapabilityAssessment(
                CapabilityStatus.SUPPORTED,
                evidence = evidence(source = CapabilityEvidenceSource.PACKAGE_HINT),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            PlatformAssessment(
                PlatformClassification.ANDROID_TV_CERTIFIED,
                evidence = evidence(source = CapabilityEvidenceSource.PACKAGE_HINT),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            CapabilityOverride(
                CapabilityStatus.UNKNOWN,
                "Cannot override to unknown.",
                evidence(source = CapabilityEvidenceSource.MANUAL_OVERRIDE),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            DeviceCapabilityProfile.unknown(version = -1L)
        }
    }

    @Test
    fun automaticPhysicalDeviceSelectionDoesNotGuessFromUnknownSignals() {
        val profile = DeviceCapabilityProfile.unknown()
        assertEquals(PhysicalDeviceSelection.AUTOMATIC, profile.physicalDeviceSelection)
        assertEquals(PhysicalDeviceKind.UNKNOWN, profile.physicalDeviceKindAt(1_000L))

        val packageHint = evidence(source = CapabilityEvidenceSource.PACKAGE_HINT)
        val hinted = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform not certified."),
            physicalDevice = PhysicalDeviceDetection.unknown(
                "A package hint cannot distinguish a TV, box, operator STB or projector.",
                packageHint,
            ),
        )
        assertEquals(PhysicalDeviceKind.UNKNOWN, hinted.physicalDeviceKindAt(1_000L))
    }

    @Test
    fun physicalFamilyDetectionRequiresProviderOrPhysicalTestEvidence() {
        assertFailsWith<IllegalArgumentException> {
            PhysicalDeviceDetection(
                PhysicalDeviceKind.TELEVISION,
                evidence = evidence(source = CapabilityEvidenceSource.SYSTEM_API),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            PhysicalDeviceDetection(
                PhysicalDeviceKind.PROJECTOR,
                evidence = evidence(source = CapabilityEvidenceSource.PACKAGE_HINT),
            )
        }
        val proven = PhysicalDeviceDetection(
            PhysicalDeviceKind.TELEVISION,
            evidence = evidence(
                source = CapabilityEvidenceSource.PHYSICAL_TEST,
                validUntil = 1_500L,
            ),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform independent from physical family."),
            physicalDevice = proven,
        )
        assertEquals(PhysicalDeviceKind.TELEVISION, profile.physicalDeviceKindAt(1_000L))
        assertEquals(PhysicalDeviceKind.UNKNOWN, profile.physicalDeviceKindAt(2_000L))
    }

    @Test
    fun explicitPhysicalDeviceSelectionIsVersionedAndSeparateFromDetection() {
        val detected = PhysicalDeviceDetection.unknown(
            "Android public signals cannot prove the exact physical family.",
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform not certified."),
            physicalDevice = detected,
        )
        val selected = profile.withPhysicalDeviceSelection(
            PhysicalDeviceSelection.BOX_OR_HDMI_STICK,
            evidence(
                source = CapabilityEvidenceSource.USER_SELECTION,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
            ),
        )

        assertEquals(0L, profile.version)
        assertEquals(1L, selected.version)
        assertEquals(detected, selected.detectedPhysicalDevice)
        assertEquals(PhysicalDeviceKind.UNKNOWN, profile.physicalDeviceKindAt(1_001L))
        assertEquals(PhysicalDeviceKind.BOX_OR_HDMI_STICK, selected.physicalDeviceKindAt(1_001L))

        val changedInSettings = selected.withPhysicalDeviceSelection(
            PhysicalDeviceSelection.TELEVISION,
            evidence(
                source = CapabilityEvidenceSource.USER_SELECTION,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
                observedAt = 1_100L,
            ),
        )
        assertEquals(2L, changedInSettings.version)
        assertEquals(PhysicalDeviceKind.TELEVISION, changedInSettings.physicalDeviceKindAt(1_101L))
        assertEquals(PhysicalDeviceKind.BOX_OR_HDMI_STICK, selected.physicalDeviceKindAt(1_101L))
    }

    @Test
    fun clearingPhysicalDeviceSelectionReturnsToDetectionWithoutErasingEvidence() {
        val detected = PhysicalDeviceDetection(
            PhysicalDeviceKind.OPERATOR_STB,
            evidence = evidence(source = CapabilityEvidenceSource.PROVIDER_CONFIRMED),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform unknown."),
            physicalDevice = detected,
        )
        val selected = profile.withPhysicalDeviceSelection(
            PhysicalDeviceSelection.PROJECTOR,
            evidence(
                source = CapabilityEvidenceSource.USER_SELECTION,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
            ),
        )
        val automatic = selected.clearPhysicalDeviceSelection()

        assertEquals(2L, automatic.version)
        assertEquals(PhysicalDeviceSelection.AUTOMATIC, automatic.physicalDeviceSelection)
        assertEquals(detected, automatic.detectedPhysicalDevice)
        assertEquals(PhysicalDeviceKind.OPERATOR_STB, automatic.physicalDeviceKindAt(1_001L))
        assertSame(automatic, automatic.clearPhysicalDeviceSelection())
    }

    @Test
    fun physicalDeviceSelectionRejectsNonUserEvidenceAndUnknownSelectionsCannotBeForced() {
        val profile = DeviceCapabilityProfile.unknown()
        assertFailsWith<IllegalArgumentException> {
            profile.withPhysicalDeviceSelection(
                PhysicalDeviceSelection.TELEVISION,
                evidence(source = CapabilityEvidenceSource.PHYSICAL_TEST),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            profile.withPhysicalDeviceSelection(
                PhysicalDeviceSelection.AUTOMATIC,
                evidence(source = CapabilityEvidenceSource.PACKAGE_HINT),
            )
        }
    }

    @Test
    fun profileVersionOverflowIsRejectedInsteadOfWrapping() {
        val profile = DeviceCapabilityProfile.unknown(version = Long.MAX_VALUE)
        assertFailsWith<IllegalStateException> {
            profile.withCapabilityOverride(
                DeviceCapability.AV_INPUT,
                CapabilityStatus.UNAVAILABLE,
                "Manually confirmed unavailable.",
                evidence(
                    source = CapabilityEvidenceSource.MANUAL_OVERRIDE,
                    scope = CapabilityEvidenceScope.USER_CONFIGURATION,
                ),
            )
        }
    }

    @Test
    fun expiredUserPhysicalSelectionResolvesToUnknownWithoutChangingDetectedEvidence() {
        val detected = PhysicalDeviceDetection(
            PhysicalDeviceKind.OPERATOR_STB,
            evidence = evidence(source = CapabilityEvidenceSource.PROVIDER_CONFIRMED),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = PlatformAssessment.unknown("Platform remains independently classified."),
            physicalDevice = detected,
        )
        val selected = profile.withPhysicalDeviceSelection(
            PhysicalDeviceSelection.PROJECTOR,
            evidence(
                source = CapabilityEvidenceSource.USER_SELECTION,
                scope = CapabilityEvidenceScope.USER_CONFIGURATION,
                observedAt = 1_000L,
                validUntil = 1_500L,
            ),
        )

        assertEquals(PhysicalDeviceKind.PROJECTOR, selected.physicalDeviceKindAt(1_500L))
        assertEquals(PhysicalDeviceKind.UNKNOWN, selected.physicalDeviceKindAt(1_501L))
        assertEquals(PhysicalDeviceSelection.PROJECTOR, selected.physicalDeviceSelection)
        assertEquals(detected, selected.detectedPhysicalDevice)
        assertEquals(PhysicalDeviceKind.OPERATOR_STB, selected.clearPhysicalDeviceSelection().physicalDeviceKindAt(1_501L))
    }

    @Test
    fun changingAndClearingPhysicalSelectionPreservesAllDetectedProfileData() {
        val detectedPlatform = PlatformAssessment(
            PlatformClassification.AOSP_NON_CERTIFIED,
            evidence = evidence(source = CapabilityEvidenceSource.PHYSICAL_TEST),
        )
        val detectedPhysical = PhysicalDeviceDetection(
            PhysicalDeviceKind.TELEVISION,
            evidence = evidence(source = CapabilityEvidenceSource.PROVIDER_CONFIRMED),
        )
        val detectedCapabilities = mapOf(
            DeviceCapability.HDMI_INPUT to CapabilityAssessment(
                CapabilityStatus.SUPPORTED,
                evidence = evidence(source = CapabilityEvidenceSource.SYSTEM_API),
            ),
            DeviceCapability.DVB_TUNER to CapabilityAssessment.unknown("No tuner proof."),
        )
        val profile = DeviceCapabilityProfile.detected(
            platform = detectedPlatform,
            physicalDevice = detectedPhysical,
            capabilities = detectedCapabilities,
        )
        val selectedBox = profile.withPhysicalDeviceSelection(
            PhysicalDeviceSelection.BOX_OR_HDMI_STICK,
            evidence(source = CapabilityEvidenceSource.USER_SELECTION, scope = CapabilityEvidenceScope.USER_CONFIGURATION),
        )
        val selectedProjector = selectedBox.withPhysicalDeviceSelection(
            PhysicalDeviceSelection.PROJECTOR,
            evidence(source = CapabilityEvidenceSource.USER_SELECTION, scope = CapabilityEvidenceScope.USER_CONFIGURATION),
        )
        val restoredAutomatic = selectedProjector.clearPhysicalDeviceSelection()

        assertEquals(3L, restoredAutomatic.version)
        assertEquals(detectedPlatform, restoredAutomatic.detectedPlatform)
        assertEquals(detectedPhysical, restoredAutomatic.detectedPhysicalDevice)
        assertEquals(detectedCapabilities, restoredAutomatic.detectedCapabilities)
        assertEquals(PhysicalDeviceKind.TELEVISION, restoredAutomatic.physicalDeviceKindAt(1_001L))
        assertEquals(PhysicalDeviceKind.BOX_OR_HDMI_STICK, selectedBox.physicalDeviceKindAt(1_001L))
        assertEquals(PhysicalDeviceKind.PROJECTOR, selectedProjector.physicalDeviceKindAt(1_001L))
    }
}
