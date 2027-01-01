package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EngineFocusTokensTest {
    @Test
    fun `focused enabled item uses configured scale`() {
        val tokens = EngineFocusTokens(focusedScale = 1.1f)
        assertEquals(1.1f, tokens.scaleFor(focused = true, enabled = true))
    }

    @Test
    fun `unfocused or disabled item never grows`() {
        val tokens = EngineFocusTokens(focusedScale = 1.1f)
        assertEquals(1f, tokens.scaleFor(focused = false, enabled = true))
        assertEquals(1f, tokens.scaleFor(focused = true, enabled = false))
    }

    @Test
    fun `invalid tokens are rejected`() {
        assertFailsWith<IllegalArgumentException> { EngineFocusTokens(focusedScale = 0.9f) }
        assertFailsWith<IllegalArgumentException> { EngineFocusTokens(borderWidthDp = -1f) }
        assertFailsWith<IllegalArgumentException> { EngineFocusTokens(animationDurationMs = -1) }
    }
}
