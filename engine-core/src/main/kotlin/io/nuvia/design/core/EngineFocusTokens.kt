package io.nuvia.design.core

/**
 * Platform-neutral visual focus contract for TV components.
 *
 * Defaults are starting values to validate by measured frame/focus tests on
 * real hardware, not product guarantees. [animationDurationMs] may be 0 when
 * the host capability profile asks for reduced motion.
 */
data class EngineFocusTokens(
    val focusedScale: Float = 1.06f,
    val borderWidthDp: Float = 3f,
    val cornerRadiusDp: Float = 16f,
    val animationDurationMs: Int = 150,
    val requestInitialFocus: Boolean = false,
) {
    init {
        require(focusedScale.isFinite() && focusedScale >= 1f) {
            "Focused scale must be finite and at least 1."
        }
        require(borderWidthDp.isFinite() && borderWidthDp >= 0f)
        require(cornerRadiusDp.isFinite() && cornerRadiusDp >= 0f)
        require(animationDurationMs >= 0)
    }

    /** Scale actually applied: disabled or unfocused items never grow. */
    fun scaleFor(focused: Boolean, enabled: Boolean): Float =
        if (focused && enabled) focusedScale else 1f
}
