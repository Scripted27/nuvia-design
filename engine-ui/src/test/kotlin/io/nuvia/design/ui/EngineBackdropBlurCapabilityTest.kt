package io.nuvia.design.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineBackdropBlurCapabilityTest {
    @Test
    fun blurRequiresAndroid12AndARealPreviewRenderer() {
        assertFalse(supportsBackdropBlur(30, hasPreviewRenderer = true))
        assertFalse(supportsBackdropBlur(31, hasPreviewRenderer = false))
        assertTrue(supportsBackdropBlur(31, hasPreviewRenderer = true))
        assertTrue(supportsBackdropBlur(36, hasPreviewRenderer = true))
    }
}
