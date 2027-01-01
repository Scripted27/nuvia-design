package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PhysicalSelectionRecordTest {
    @Test
    fun roundTripsEveryExplicitChoiceIncludingAutomatic() {
        for (selection in PhysicalDeviceSelection.entries) {
            val record = PhysicalSelectionRecord(selection, 1L, 123L)
            assertEquals(record, PhysicalSelectionRecord.decode(record.encode()))
        }
        assertEquals("1:1:123:AUTOMATIC", PhysicalSelectionRecord(PhysicalDeviceSelection.AUTOMATIC, 1L, 123L).encode())
    }

    @Test
    fun rejectsMalformedUnknownAndFutureSchemas() {
        for (value in listOf("", "2:1:123:TELEVISION", "1:0:123:TELEVISION",
            "1:1:-1:TELEVISION", "1:1:123:NEW_KIND", "1:1:123:0",
            "1:9223372036854775808:123:PROJECTOR", "1:1:123:TELEVISION:extra")) {
            assertNull(PhysicalSelectionRecord.decode(value), value)
        }
    }

    @Test
    fun changesAreVersionedAndPreserveDetectedProfile() {
        val original = DeviceCapabilityProfile.unknown()
        val first = PhysicalSelectionRecord(PhysicalDeviceSelection.BOX_OR_HDMI_STICK, 1L, 100L)
        val changed = first.next(PhysicalDeviceSelection.PROJECTOR, 200L)
        val restored = assertNotNull(PhysicalSelectionRecord.decode(changed.encode()))
        val profile = restored.applyTo(original)
        assertEquals(2L, restored.revision)
        assertEquals(PhysicalDeviceKind.PROJECTOR, profile.physicalDeviceKindAt(200L))
        assertEquals(PhysicalDeviceKind.UNKNOWN, profile.physicalDeviceKindAt(199L))
        assertEquals(original.detectedPlatform, profile.detectedPlatform)
        assertEquals(original.detectedPhysicalDevice, profile.detectedPhysicalDevice)
        assertEquals(original.detectedCapabilities, profile.detectedCapabilities)
        val automatic = restored.next(PhysicalDeviceSelection.AUTOMATIC, 300L).applyTo(original)
        assertEquals(PhysicalDeviceKind.UNKNOWN, automatic.physicalDeviceKindAt(300L))
        assertEquals(PhysicalDeviceSelection.AUTOMATIC, automatic.physicalDeviceSelection)
    }

    @Test
    fun refusesRevisionOverflow() {
        val record = PhysicalSelectionRecord(PhysicalDeviceSelection.AUTOMATIC, Long.MAX_VALUE, 0L)
        assertFailsWith<IllegalStateException> { record.next(PhysicalDeviceSelection.TELEVISION, 1L) }
    }
}
