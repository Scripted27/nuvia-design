package io.nuvia.design.core

/**
 * Continuous appearance controls shared by every semantic theme color.
 * All values are platform-neutral; Compose/Android adapters map blur to their renderer.
 *
 * materialOpacity: 0 = fully transparent glass, 1 = opaque/matte.
 * blurRadiusDp: independent menu/background blur radius.
 * lightDarkBalance: 0 = light endpoint, 1 = dark endpoint, with every value between.
 */
data class ThemeAppearanceTokens(
    val blurRadiusDp: Float = 0f,
    val materialOpacity: Float = 1f,
    val lightDarkBalance: Float = 0.5f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val colorIntensity: Float = 1f,
) {
    init {
        require(blurRadiusDp.isFinite() && blurRadiusDp in 0f..100f)
        require(materialOpacity.isFinite() && materialOpacity in 0f..1f)
        require(lightDarkBalance.isFinite() && lightDarkBalance in 0f..1f)
        require(brightness.isFinite() && brightness in -1f..1f)
        require(contrast.isFinite() && contrast in 0f..2f)
        require(colorIntensity.isFinite() && colorIntensity in 0f..2f)
    }
}

/** Per-color result: the caller's exact color is adjusted, not only an accent/surface role. */
data class AdjustedThemeColor(val argb: Long, val blurRadiusDp: Float)

/**
 * Applies the same continuous appearance controls to any caller-provided ARGB color.
 * This intentionally accepts a color argument instead of hard-coding semantic roles.
 */
fun ThemeAppearanceTokens.applyToColor(argb: Long): AdjustedThemeColor {
    require(argb in 0L..0xFFFFFFFFL) { "Color must be an unsigned 32-bit ARGB value." }
    val a = ((argb ushr 24) and 0xFF).toInt()
    val channels = intArrayOf(
        ((argb ushr 16) and 0xFF).toInt(),
        ((argb ushr 8) and 0xFF).toInt(),
        (argb and 0xFF).toInt(),
    )
    val average = channels.average()
    val adjusted = channels.map { channel ->
        val balanced = channel + (127.5 - channel) * ((lightDarkBalance - 0.5f) * 0.16f)
        val contrasted = (balanced - 127.5) * contrast + 127.5
        val brightened = contrasted + brightness * 127.5
        val saturated = average + (brightened - average) * colorIntensity
        saturated.coerceIn(0.0, 255.0).toInt()
    }
    val outputAlpha = (a * materialOpacity).toInt().coerceIn(0, 255)
    val output = (outputAlpha.toLong() shl 24) or
        (adjusted[0].toLong() shl 16) or
        (adjusted[1].toLong() shl 8) or adjusted[2].toLong()
    return AdjustedThemeColor(output, blurRadiusDp)
}
