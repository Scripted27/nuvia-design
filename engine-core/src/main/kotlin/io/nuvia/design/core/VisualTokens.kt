package io.nuvia.design.core

/**
 * Semantic ARGB palette values. The core stores packed ARGB integers only;
 * Android/Compose adapters are responsible for converting them to renderer types.
 */
data class ColorPaletteTokens(
    val background: Long,
    val surface: Long,
    val elevatedSurface: Long,
    val primary: Long,
    val onPrimary: Long,
    val text: Long,
    val secondaryText: Long,
    val outline: Long,
    val focus: Long,
) {
    init {
        listOf(
            background, surface, elevatedSurface, primary, onPrimary,
            text, secondaryText, outline, focus,
        ).forEach { require(it in 0x00000000L..0xFFFFFFFFL) { "Colors must be unsigned 32-bit ARGB values." } }
    }
}

object ColorPalettes {
    val light = ColorPaletteTokens(
        background = 0xFFF6F7F9L,
        surface = 0xFFFFFFFFL,
        elevatedSurface = 0xFFFFFFFFL,
        primary = 0xFF2457A7L,
        onPrimary = 0xFFFFFFFFL,
        text = 0xFF171A20L,
        secondaryText = 0xFF555D6BL,
        outline = 0xFF66707EL, // >= 4.5:1 on light background and surface
        focus = 0xFF176B58L,
    )

    val dark = ColorPaletteTokens(
        background = 0xFF101318L,
        surface = 0xFF191E26L,
        elevatedSurface = 0xFF242B36L,
        primary = 0xFF9CC2FFL,
        onPrimary = 0xFF102F60L,
        text = 0xFFE6EAF1L,
        secondaryText = 0xFFB7C0CFL,
        outline = 0xFF8793A5L,
        focus = 0xFF78D7C2L,
    )

    fun resolve(mode: ThemeMode, systemDark: Boolean): ColorPaletteTokens = when (mode) {
        ThemeMode.LIGHT -> light
        ThemeMode.DARK -> dark
        ThemeMode.SYSTEM -> if (systemDark) dark else light
    }
}

/** Consistent 4 dp-based spacing scale with explicit, overridable semantic slots. */
data class SpacingTokens(
    val xxs: Float = 2f,
    val xs: Float = 4f,
    val sm: Float = 8f,
    val md: Float = 12f,
    val lg: Float = 16f,
    val xl: Float = 24f,
    val xxl: Float = 32f,
    val xxxl: Float = 48f,
) {
    init {
        val values = listOf(xxs, xs, sm, md, lg, xl, xxl, xxxl)
        require(values.all { it.isFinite() && it >= 0f }) { "Spacing values must be finite and non-negative." }
        require(values.zipWithNext().all { (a, b) -> a <= b }) { "Spacing scale must be monotonically non-decreasing." }
    }
}

/** Font sizes and line heights are expressed in sp by convention, without Android types. */
data class TypographyTokens(
    val captionSizeSp: Float = 12f,
    val bodySizeSp: Float = 16f,
    val subtitleSizeSp: Float = 20f,
    val titleSizeSp: Float = 28f,
    val displaySizeSp: Float = 36f,
    val bodyLineHeightSp: Float = 24f,
    val titleLineHeightSp: Float = 34f,
) {
    init {
        val sizes = listOf(captionSizeSp, bodySizeSp, subtitleSizeSp, titleSizeSp, displaySizeSp)
        require(sizes.all { it.isFinite() && it > 0f }) { "Font sizes must be finite and positive." }
        require(sizes.zipWithNext().all { (a, b) -> a <= b }) { "Typography sizes must be monotonically non-decreasing." }
        require(bodyLineHeightSp.isFinite() && bodyLineHeightSp >= bodySizeSp)
        require(titleLineHeightSp.isFinite() && titleLineHeightSp >= titleSizeSp)
    }
}

/**
 * Semantic geometry for shared Compose components. Values are dp by convention;
 * engine-core intentionally keeps Android/Compose types out of the contract.
 */
data class ComponentTokens(
    val tabCornerRadiusDp: Float = 18f,
    val tabItemSpacingDp: Float = 4f,
    val tabHorizontalPaddingDp: Float = 20f,
    val tabVerticalPaddingDp: Float = 12f,
    val tabBorderWidthDp: Float = 1f,
    val tabFocusedBorderWidthDp: Float = 2f,
    val panelBorderWidthDp: Float = 1f,
    val panelContentPaddingDp: Float = 24f,
) {
    init {
        val nonNegative = listOf(
            tabCornerRadiusDp, tabItemSpacingDp, tabHorizontalPaddingDp,
            tabVerticalPaddingDp, tabBorderWidthDp, panelBorderWidthDp,
            panelContentPaddingDp,
        )
        require(nonNegative.all { it.isFinite() && it >= 0f }) {
            "Component dimensions must be finite and non-negative."
        }
        require(tabFocusedBorderWidthDp.isFinite() && tabFocusedBorderWidthDp >= tabBorderWidthDp) {
            "Focused tab border must be finite and at least as wide as the normal border."
        }
    }
}

/** Complete platform-neutral visual contract, independent from Android and Compose. */
data class VisualTokens(
    val lightColors: ColorPaletteTokens = ColorPalettes.light,
    val darkColors: ColorPaletteTokens = ColorPalettes.dark,
    val spacing: SpacingTokens = SpacingTokens(),
    val typography: TypographyTokens = TypographyTokens(),
    val animation: AnimationTokens = AnimationTokens(),
    val components: ComponentTokens = ComponentTokens(),
) {
    fun colorsFor(mode: ThemeMode, systemDark: Boolean): ColorPaletteTokens =
        when (mode) {
            ThemeMode.LIGHT -> lightColors
            ThemeMode.DARK -> darkColors
            ThemeMode.SYSTEM -> if (systemDark) darkColors else lightColors
        }

    /** Resolves a caller-selected hardware tier without probing platform APIs. */
    fun forHardware(profile: HardwareProfile): VisualTokens =
        copy(animation = animation.forHardware(profile))
}
