package dev.nuvia.design.core

/**
 * Platform-neutral design values. Android/Compose adapters translate these values
 * to platform types; this module deliberately has no Android dependency.
 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class IconShape { CIRCLE, ROUNDED, SQUIRCLE }

data class IconTokens(
    val sizeDp: Float = 32f,
    val shape: IconShape = IconShape.CIRCLE,
) {
    init {
        require(sizeDp.isFinite() && sizeDp > 0f) { "Icon size must be finite and positive." }
    }
}

data class MenuTokens(
    val widthDp: Float = 544f,
    val heightDp: Float = 720f,
    val cornerRadiusDp: Float = 24f,
) {
    init {
        require(widthDp.isFinite() && widthDp > 0f)
        require(heightDp.isFinite() && heightDp > 0f)
        require(cornerRadiusDp.isFinite() && cornerRadiusDp >= 0f)
        require(cornerRadiusDp <= minOf(widthDp, heightDp) / 2f)
    }
}

data class DesignTokens(
    val icons: IconTokens = IconTokens(),
    val menus: MenuTokens = MenuTokens(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)
