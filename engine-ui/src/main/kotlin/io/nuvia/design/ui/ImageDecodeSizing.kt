package io.nuvia.design.ui

import android.graphics.Bitmap
import android.graphics.Rect
import io.nuvia.design.core.ImageScaleMode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal data class ImageOutputSize(val width: Int, val height: Int)

internal fun calculateImageSampleSize(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
): Int {
    require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
    var sample = 1
    while (
        sourceWidth / (sample * 2) >= targetWidth &&
        sourceHeight / (sample * 2) >= targetHeight
    ) {
        sample *= 2
    }
    return sample
}

internal fun calculateImageOutputSize(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
    scaleMode: ImageScaleMode,
): ImageOutputSize {
    require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
    if (scaleMode == ImageScaleMode.FILL_BOUNDS) return ImageOutputSize(targetWidth, targetHeight)
    val widthScale = targetWidth.toFloat() / sourceWidth
    val heightScale = targetHeight.toFloat() / sourceHeight
    val scale = when (scaleMode) {
        ImageScaleMode.FIT -> min(1f, min(widthScale, heightScale))
        ImageScaleMode.CROP -> max(widthScale, heightScale)
        ImageScaleMode.FILL_BOUNDS -> 1f
    }
    return ImageOutputSize(
        (sourceWidth * scale).roundToInt().coerceAtLeast(1),
        (sourceHeight * scale).roundToInt().coerceAtLeast(1),
    )
}

internal fun scaleImageVariant(
    source: Bitmap,
    targetWidth: Int,
    targetHeight: Int,
    scaleMode: ImageScaleMode,
): Bitmap {
    val size = calculateImageOutputSize(source.width, source.height, targetWidth, targetHeight, scaleMode)
    val scaled = if (size.width == source.width && size.height == source.height) {
        source
    } else {
        Bitmap.createScaledBitmap(source, size.width, size.height, true)
    }
    if (scaleMode != ImageScaleMode.CROP) return scaled
    val cropLeft = ((scaled.width - targetWidth) / 2).coerceAtLeast(0)
    val cropTop = ((scaled.height - targetHeight) / 2).coerceAtLeast(0)
    val cropWidth = min(targetWidth, scaled.width)
    val cropHeight = min(targetHeight, scaled.height)
    if (cropWidth == scaled.width && cropHeight == scaled.height) return scaled
    val cropped = Bitmap.createBitmap(scaled, cropLeft, cropTop, cropWidth, cropHeight, null, true)
    if (scaled !== source && !scaled.isRecycled) scaled.recycle()
    return cropped
}
