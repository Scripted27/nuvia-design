package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveMotionTokensTest {
    @Test
    fun defaultsRemainCompatibleWithHeroRotationContract() {
        val tokens = AnimationTokens()
        val hero = tokens.toHeroMotionTokens()
        assertEquals(8_000L, hero.rotationIntervalMs)
        assertEquals(700L, hero.crossfadeDurationMs)
        assertTrue(hero.expensiveEffectsEnabled)
    }

    @Test
    fun constrainedProfileBoundsAnimationWorkAndDisablesExpensiveEffects() {
        val resolved = VisualTokens().forHardware(HardwareProfile.CONSTRAINED)
        assertEquals(1, resolved.animation.maxConcurrentAnimations)
        assertFalse(resolved.animation.expensiveEffectsEnabled)
        assertFalse(resolved.animation.parallaxEnabled)
        assertTrue(resolved.animation.screenTransitionDurationMs <= 160L)
        assertTrue(resolved.animation.focusTransitionDurationMs <= 90L)
        assertTrue(resolved.animation.heroRotationIntervalMs >= 10_000L)
        assertTrue(resolved.animation.heroCrossfadeDurationMs <= 400L)
    }

    @Test
    fun hardwareResolutionPreservesUserReducedMotionPreference() {
        val resolved = VisualTokens(animation = AnimationTokens(reduceMotion = true))
            .forHardware(HardwareProfile.CONSTRAINED)
        assertTrue(resolved.animation.reduceMotion)
        assertTrue(resolved.animation.toHeroMotionTokens().reduceMotion)
    }

    @Test
    fun standardProfileDoesNotChangeCallerTokens() {
        val original = AnimationTokens(screenTransitionDurationMs = 300L, maxConcurrentAnimations = 2)
        assertEquals(original, original.forHardware(HardwareProfile.STANDARD))
    }

    @Test
    fun invalidAnimationBudgetsAreRejected() {
        assertFailsWith<IllegalArgumentException> { AnimationTokens(screenTransitionDurationMs = -1L) }
        assertFailsWith<IllegalArgumentException> { AnimationTokens(heroRotationIntervalMs = 0L) }
        assertFailsWith<IllegalArgumentException> { AnimationTokens(maxConcurrentAnimations = 0) }
    }
}
