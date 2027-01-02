package io.nuvia.design.core

/**
 * Platform-neutral animation policy. Durations are milliseconds; the core does
 * not inspect Android APIs, device models, refresh rates, or system settings.
 */
data class AnimationTokens(
    val screenTransitionDurationMs: Long = 220L,
    val focusTransitionDurationMs: Long = 120L,
    val heroRotationIntervalMs: Long = 8_000L,
    val heroCrossfadeDurationMs: Long = 700L,
    val maxConcurrentAnimations: Int = 3,
    val reduceMotion: Boolean = false,
    val expensiveEffectsEnabled: Boolean = true,
    val parallaxEnabled: Boolean = true,
) {
    init {
        require(screenTransitionDurationMs >= 0L)
        require(focusTransitionDurationMs >= 0L)
        require(heroRotationIntervalMs > 0L)
        require(heroCrossfadeDurationMs > 0L)
        require(maxConcurrentAnimations >= 1)
    }

    fun forHardware(profile: HardwareProfile): AnimationTokens = when (profile) {
        HardwareProfile.CAPABLE -> copy(
            maxConcurrentAnimations = maxOf(maxConcurrentAnimations, 4),
            expensiveEffectsEnabled = true,
            parallaxEnabled = true,
        )
        HardwareProfile.STANDARD -> this
        HardwareProfile.CONSTRAINED -> copy(
            screenTransitionDurationMs = minOf(screenTransitionDurationMs, 160L),
            focusTransitionDurationMs = minOf(focusTransitionDurationMs, 90L),
            heroRotationIntervalMs = maxOf(heroRotationIntervalMs, 10_000L),
            heroCrossfadeDurationMs = minOf(heroCrossfadeDurationMs, 400L),
            maxConcurrentAnimations = 1,
            expensiveEffectsEnabled = false,
            parallaxEnabled = false,
        )
    }

    fun toHeroMotionTokens(): HeroMotionTokens = HeroMotionTokens(
        rotationIntervalMs = heroRotationIntervalMs,
        crossfadeDurationMs = heroCrossfadeDurationMs,
        reduceMotion = reduceMotion,
        expensiveEffectsEnabled = expensiveEffectsEnabled,
    )
}

/**
 * A policy tier supplied by the host application after its own capability and
 * performance assessment. It is intentionally not inferred from Android APIs.
 */
enum class HardwareProfile {
    CAPABLE,
    STANDARD,
    CONSTRAINED,
}
