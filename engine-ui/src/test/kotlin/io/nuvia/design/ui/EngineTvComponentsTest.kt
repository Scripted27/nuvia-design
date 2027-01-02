package io.nuvia.design.ui

import io.nuvia.design.core.EngineFocusTokens
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineTvComponentsTest {
    @Test
    fun contentStatesCoverLoadingEmptyErrorUnavailable() {
        assertEquals(
            listOf("LOADING", "EMPTY", "ERROR", "UNAVAILABLE"),
            EngineContentStateKind.entries.map { it.name },
        )
    }

    @Test
    fun focusVisualScaleFollowsTokensOnlyWhenFocusedAndEnabled() {
        val tokens = EngineFocusTokens(focusedScale = 1.1f, animationDurationMs = 0)
        assertEquals(1.1f, tokens.scaleFor(focused = true, enabled = true), 0f)
        assertEquals(1f, tokens.scaleFor(focused = false, enabled = true), 0f)
        assertEquals(1f, tokens.scaleFor(focused = true, enabled = false), 0f)
    }
}
