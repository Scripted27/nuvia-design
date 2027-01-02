package io.nuvia.design.core

/** Placement is presentation-only; tab focus and navigation state remain independent. */
enum class TabBarPlacement { TOP, BOTTOM, START, END, FLOATING }

/** A tab bar may be fully transparent, translucent, or backed by a chosen solid ARGB colour. */
data class TabPresentationTokens(
    val placement: TabBarPlacement = TabBarPlacement.TOP,
    val backgroundArgb: Long = 0xE6202630L,
    val backgroundOpacity: Float = 0.90f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val widthDp: Float = 0f,
    val heightDp: Float = 0f,
    val cornerRadiusDp: Float = 18f,
    val borderArgb: Long = 0x667F91A8L,
    val borderWidthDp: Float = 1f,
    val itemSpacingDp: Float = 8f,
    val horizontalPaddingDp: Float = 16f,
    val verticalPaddingDp: Float = 8f,
) {
    init {
        require(backgroundArgb in 0L..0xFFFFFFFFL && borderArgb in 0L..0xFFFFFFFFL)
        require(backgroundOpacity.isFinite() && backgroundOpacity in 0f..1f)
        require(listOf(offsetXDp, offsetYDp, widthDp, heightDp, cornerRadiusDp, borderWidthDp,
            itemSpacingDp, horizontalPaddingDp, verticalPaddingDp).all { it.isFinite() && it >= 0f })
    }
}

enum class MenuPlacement { FIXED, FLOATING }
enum class MenuBackdropMode { IMAGE_VISIBLE, BLURRED_PREVIEW, OPAQUE }

/**
 * Menu surface contract. BLURRED_PREVIEW is a renderer request, not a promise that
 * Compose can blur pixels behind itself. The UI adapter must supply a real backdrop
 * renderer; otherwise resolution safely falls back to an opaque surface.
 */
data class MenuPresentationTokens(
    val placement: MenuPlacement = MenuPlacement.FIXED,
    val backdropMode: MenuBackdropMode = MenuBackdropMode.OPAQUE,
    val surfaceArgb: Long = 0xE6202630L,
    val surfaceOpacity: Float = 0.90f,
    val blurRadiusDp: Float = 22f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val widthDp: Float = 320f,
    val heightDp: Float = 0f,
    val cornerRadiusDp: Float = 20f,
    val borderArgb: Long = 0x667F91A8L,
    val borderWidthDp: Float = 1f,
    val textArgb: Long = 0xFFFFFFFFL,
    val focusArgb: Long = 0xFF78D7C2L,
) {
    init {
        require(surfaceArgb in 0L..0xFFFFFFFFL && borderArgb in 0L..0xFFFFFFFFL)
        require(textArgb in 0L..0xFFFFFFFFL && focusArgb in 0L..0xFFFFFFFFL)
        require(surfaceOpacity.isFinite() && surfaceOpacity in 0f..1f)
        require(blurRadiusDp.isFinite() && blurRadiusDp in 0f..100f)
        require(listOf(offsetXDp, offsetYDp, widthDp, heightDp, cornerRadiusDp, borderWidthDp)
            .all { it.isFinite() && it >= 0f })
        require(widthDp > 0f)
    }
}

data class ResolvedMenuPresentation(
    val effectiveBackdropMode: MenuBackdropMode,
    val effectiveOpacity: Float,
    val effectiveBlurRadiusDp: Float,
    val usedFallback: Boolean,
)

/** Resolves renderer capability without changing the user's saved presentation choice. */
fun MenuPresentationTokens.resolve(hasBackdropRenderer: Boolean): ResolvedMenuPresentation {
    val fallback = backdropMode == MenuBackdropMode.BLURRED_PREVIEW && !hasBackdropRenderer
    val mode = if (fallback) MenuBackdropMode.OPAQUE else backdropMode
    return ResolvedMenuPresentation(
        effectiveBackdropMode = mode,
        effectiveOpacity = if (mode == MenuBackdropMode.OPAQUE) 1f else surfaceOpacity,
        effectiveBlurRadiusDp = if (mode == MenuBackdropMode.BLURRED_PREVIEW) blurRadiusDp else 0f,
        usedFallback = fallback,
    )
}

/** Alpha-composites two ARGB colours and returns an opaque final surface colour. */
fun compositePresentationColor(foregroundArgb: Long, backgroundArgb: Long, opacity: Float): Long {
    require(foregroundArgb in 0L..0xFFFFFFFFL && backgroundArgb in 0L..0xFFFFFFFFL)
    require(opacity.isFinite() && opacity in 0f..1f)
    val fgAlpha = ((foregroundArgb ushr 24) and 0xFF) / 255.0 * opacity
    val bgAlpha = ((backgroundArgb ushr 24) and 0xFF) / 255.0
    val outAlpha = fgAlpha + bgAlpha * (1.0 - fgAlpha)
    fun channel(shift: Int): Long {
        val fg = ((foregroundArgb ushr shift) and 0xFF).toDouble()
        val bg = ((backgroundArgb ushr shift) and 0xFF).toDouble()
        if (outAlpha <= 0.0) return 0L
        return ((fg * fgAlpha + bg * bgAlpha * (1.0 - fgAlpha)) / outAlpha)
            .toLong().coerceIn(0L, 255L)
    }
    val a = (outAlpha * 255.0).toLong().coerceIn(0L, 255L)
    return (a shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

/** Resolves menu text/focus colours against the actual opaque composed surface. */
data class AccessibleMenuColors(val textArgb: Long, val focusArgb: Long)
fun MenuPresentationTokens.resolveAccessibleColors(finalOpaqueBackgroundArgb: Long): AccessibleMenuColors {
    require(((finalOpaqueBackgroundArgb ushr 24) and 0xFF) == 0xFFL) {
        "Pass the final opaque colour after backdrop and surface composition."
    }
    return AccessibleMenuColors(
        textArgb = resolveAccessibleTextColor(textArgb, finalOpaqueBackgroundArgb),
        focusArgb = resolveAccessibleTextColor(focusArgb, finalOpaqueBackgroundArgb),
    )
}
