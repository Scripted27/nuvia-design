package io.nuvia.design.ui

import io.nuvia.design.core.EngineFocusTokens
import kotlin.test.Test
import kotlin.test.assertEquals

class EngineTvComponentsTest {
    @Test
    fun `content states cover loading empty error unavailable`() {
        assertEquals(
            listOf("LOADING", "EMPTY", "ERROR", "UNAVAILABLE"),
            EngineContentStateKind.entries.map { it.name },
        )
    }

    @Test
    fun `focus visual scale follows tokens only when focused and enabled`() {
        val tokens = EngineFocusTokens(focusedScale = 1.1f, animationDurationMs = 0)
        assertEquals(1.1f, tokens.scaleFor(focused = true, enabled = true))
        assertEquals(1f, tokens.scaleFor(focused = false, enabled = true))
        assertEquals(1f, tokens.scaleFor(focused = true, enabled = false))
    }
}
