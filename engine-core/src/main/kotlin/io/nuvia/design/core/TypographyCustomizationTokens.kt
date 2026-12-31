package io.nuvia.design.core

/**
 * A platform-neutral catalogue of Android system font families. Apps may add
 * their own licensed families in their own module; the engine ships no paid fonts.
 */
data class FontFamilyOption(
    val id: String,
    val label: String,
    val platformFamilyName: String,
)

object FontFamilyCatalog {
    val options: List<FontFamilyOption> = listOf(
        FontFamilyOption("sans-serif", "Sans", "sans-serif"),
        FontFamilyOption("sans-serif-thin", "Sans Thin", "sans-serif-thin"),
        FontFamilyOption("sans-serif-light", "Sans Light", "sans-serif-light"),
        FontFamilyOption("sans-serif-medium", "Sans Medium", "sans-serif-medium"),
        FontFamilyOption("sans-serif-black", "Sans Black", "sans-serif-black"),
        FontFamilyOption("sans-serif-condensed", "Sans Condensed", "sans-serif-condensed"),
        FontFamilyOption("sans-serif-condensed-light", "Sans Condensed Light", "sans-serif-condensed-light"),
        FontFamilyOption("sans-serif-condensed-medium", "Sans Condensed Medium", "sans-serif-condensed-medium"),
        FontFamilyOption("sans-serif-smallcaps", "Sans Small Caps", "sans-serif-smallcaps"),
        FontFamilyOption("serif", "Serif", "serif"),
        FontFamilyOption("serif-monospace", "Serif Monospace", "serif-monospace"),
        FontFamilyOption("monospace", "Monospace", "monospace"),
        FontFamilyOption("casual", "Casual", "casual"),
        FontFamilyOption("cursive", "Cursive", "cursive"),
    )

    fun find(id: String): FontFamilyOption? = options.firstOrNull { it.id == id }
}

/**
 * Free user-facing typography controls. Font size is an absolute sp value;
 * weight uses the standard 100..900 scale. Text colour remains the saved request,
 * while resolveTextColor() adapts the rendered colour when contrast needs help.
 */
data class TypographyCustomizationTokens(
    val fontFamilyId: String = "sans-serif",
    val textColorArgb: Long = 0xFFF1F4F8L,
    val fontWeight: Int = 400,
    val fontSizeSp: Float = 16f,
    val lineHeightMultiplier: Float = 1.5f,
    val minimumContrastRatio: Float = 4.5f,
) {
    init {
        require(FontFamilyCatalog.find(fontFamilyId) != null) { "Choose a font family from FontFamilyCatalog." }
        require(textColorArgb in 0L..0xFFFFFFFFL) { "Text colour must be unsigned 32-bit ARGB." }
        require(fontWeight in 100..900 && fontWeight % 100 == 0) { "Font weight must be 100..900 in steps of 100." }
        require(fontSizeSp.isFinite() && fontSizeSp in 8f..96f) { "Font size must be within 8..96 sp." }
        require(lineHeightMultiplier.isFinite() && lineHeightMultiplier in 1f..2.2f)
        require(minimumContrastRatio == 4.5f) {
            "Typography contrast cannot be configured below WCAG AA normal-text contrast (4.5:1)."
        }
    }

    /**
     * Resolve the requested text colour against the final, opaque background.
     * The appearance controls are applied to the user's text colour first; the
     * contrast correction then guarantees the configured ratio for that exact
     * composited background. Callers must pass the final background after all
     * material/appearance processing, not a translucent surface colour.
     */
    fun resolveTextColor(
        finalBackgroundArgb: Long,
        appearance: ThemeAppearanceTokens = ThemeAppearanceTokens(),
    ): Long {
        require(((finalBackgroundArgb ushr 24) and 0xFF) == 0xFFL) {
            "Contrast resolution requires the final opaque background colour."
        }
        val adjustedText = appearance.applyToColor(textColorArgb).argb
        return resolveAccessibleTextColor(adjustedText, finalBackgroundArgb, minimumContrastRatio)
    }
}

/** WCAG 2.x contrast ratio for opaque sRGB ARGB colours. */
fun contrastRatio(foregroundArgb: Long, backgroundArgb: Long): Double {
    require(((foregroundArgb ushr 24) and 0xFF) == 0xFFL)
    require(((backgroundArgb ushr 24) and 0xFF) == 0xFFL)
    val first = relativeLuminance(foregroundArgb)
    val second = relativeLuminance(backgroundArgb)
    return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
}

/**
 * Preserves the requested hue as far as possible. If the requested colour fails
 * contrast, it finds the smallest RGB interpolation toward a black or white
 * endpoint that itself meets the requested ratio. For a mid-luminance background
 * only one endpoint may be sufficient; the other is deliberately not treated as
 * an error. At least one endpoint always reaches 4.5:1 for an opaque sRGB colour.
 */
fun resolveAccessibleTextColor(
    requestedForegroundArgb: Long,
    backgroundArgb: Long,
    minimumContrastRatio: Float = 4.5f,
): Long {
    require(requestedForegroundArgb in 0L..0xFFFFFFFFL)
    require(backgroundArgb in 0L..0xFFFFFFFFL && ((backgroundArgb ushr 24) and 0xFF) == 0xFFL)
    require(minimumContrastRatio == 4.5f)

    val opaqueRequested = compositeOver(requestedForegroundArgb, backgroundArgb)
    if (contrastRatio(opaqueRequested, backgroundArgb) >= minimumContrastRatio) return opaqueRequested

    val black = closestContrastingEndpointOrNull(opaqueRequested, backgroundArgb, 0xFF000000L, minimumContrastRatio)
    val white = closestContrastingEndpointOrNull(opaqueRequested, backgroundArgb, 0xFFFFFFFFL, minimumContrastRatio)
    return when {
        black == null && white == null -> error("No text colour can satisfy the required contrast for this background.")
        black == null -> requireNotNull(white)
        white == null -> black
        colorDistance(opaqueRequested, black) <= colorDistance(opaqueRequested, white) -> black
        else -> white
    }
}

private fun closestContrastingEndpointOrNull(
    source: Long,
    background: Long,
    endpoint: Long,
    minimum: Float,
): Long? {
    if (contrastRatio(endpoint, background) < minimum) return null
    var low = 0.0
    var high = 1.0
    repeat(28) {
        val middle = (low + high) / 2.0
        val candidate = interpolate(source, endpoint, middle)
        if (contrastRatio(candidate, background) >= minimum) high = middle else low = middle
    }
    return interpolate(source, endpoint, high)
}

private fun interpolate(from: Long, to: Long, fraction: Double): Long {
    fun channel(shift: Int): Long {
        val a = ((from ushr shift) and 0xFF).toDouble()
        val b = ((to ushr shift) and 0xFF).toDouble()
        return (a + (b - a) * fraction).toLong().coerceIn(0L, 255L)
    }
    return 0xFF000000L or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun compositeOver(foreground: Long, background: Long): Long {
    val alpha = ((foreground ushr 24) and 0xFF) / 255.0
    fun channel(shift: Int): Long {
        val fg = ((foreground ushr shift) and 0xFF).toDouble()
        val bg = ((background ushr shift) and 0xFF).toDouble()
        return (fg * alpha + bg * (1.0 - alpha)).toLong().coerceIn(0L, 255L)
    }
    return 0xFF000000L or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun colorDistance(first: Long, second: Long): Double {
    val red = ((first ushr 16) and 0xFF) - ((second ushr 16) and 0xFF)
    val green = ((first ushr 8) and 0xFF) - ((second ushr 8) and 0xFF)
    val blue = (first and 0xFF) - (second and 0xFF)
    return (red * red + green * green + blue * blue).toDouble()
}

private fun relativeLuminance(argb: Long): Double {
    fun linear(shift: Int): Double {
        val srgb = ((argb ushr shift) and 0xFF) / 255.0
        return if (srgb <= 0.04045) srgb / 12.92 else Math.pow((srgb + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
}
