package io.nuvia.design.ui

import android.graphics.Bitmap
import io.nuvia.design.core.ImageScaleMode
import kotlin.math.min
import kotlin.math.roundToInt

internal data class ImageOutputSize(val width: Int, val height: Int)

/**
 * Power-of-two sampling that bounds the decoded allocation *before* decode.
 *
 * The classic target rule alone decodes a panoramic source (one dimension
 * below target, the other unbounded) at full size. [maxDecodedPixels] is
 * therefore a hard ceiling: sampling keeps doubling until the decoded pixel
 * count fits, even when that goes below the requested target. The default
 * ceiling derives from the target itself (4x its pixel count, enough for a
 * 2x-per-axis quality margin); callers with a byte budget pass
 * `budgetBytes / 4` for ARGB_8888.
 */
internal fun calculateImageSampleSize(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
    maxDecodedPixels: Long = targetWidth.toLong() * targetHeight.toLong() * 4L,
): Int {
    require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
    require(maxDecodedPixels > 0L)
    var sample = 1L
    while (
        sourceWidth / (sample * 2) >= targetWidth &&
        sourceHeight / (sample * 2) >= targetHeight
    ) {
        sample *= 2
    }
    fun decodedPixels(s: Long): Long {
        val w = (sourceWidth + s - 1) / s
        val h = (sourceHeight + s - 1) / s
        return w * h
    }
    while (decodedPixels(sample) > maxDecodedPixels && sample < (1L shl 30)) {
        sample *= 2
    }
    return sample.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}

internal fun calculateImageOutputSize(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
    scaleMode: ImageScaleMode,
): ImageOutputSize {
    require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
    // CROP and FILL_BOUNDS both deliver exactly the target bounds. Returning
    // the pre-crop scaled size for CROP allocated an intermediate as large as
    // the aspect mismatch (a panoramic source scaled by the height ratio).
    if (scaleMode != ImageScaleMode.FIT) return ImageOutputSize(targetWidth, targetHeight)
    val widthScale = targetWidth.toFloat() / sourceWidth
    val heightScale = targetHeight.toFloat() / sourceHeight
    val scale = min(1f, min(widthScale, heightScale))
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
    if (scaleMode == ImageScaleMode.CROP) {
        // Crop the source region first, then scale that region to the target:
        // every allocation stays within the (already sample-bounded) source
        // or the target, never the aspect-mismatch intermediate.
        val targetAspect = targetWidth.toDouble() / targetHeight.toDouble()
        val sourceAspect = source.width.toDouble() / source.height.toDouble()
        val cropWidth: Int
        val cropHeight: Int
        if (sourceAspect > targetAspect) {
            cropHeight = source.height
            cropWidth = (source.height * targetAspect).roundToInt().coerceIn(1, source.width)
        } else {
            cropWidth = source.width
            cropHeight = (source.width / targetAspect).roundToInt().coerceIn(1, source.height)
        }
        val cropLeft = ((source.width - cropWidth) / 2).coerceAtLeast(0)
        val cropTop = ((source.height - cropHeight) / 2).coerceAtLeast(0)
        val region = if (cropWidth == source.width && cropHeight == source.height) {
            source
        } else {
            Bitmap.createBitmap(source, cropLeft, cropTop, cropWidth, cropHeight)
        }
        if (region.width == targetWidth && region.height == targetHeight) return region
        val scaled = Bitmap.createScaledBitmap(region, targetWidth, targetHeight, true)
        if (region !== source && region !== scaled && !region.isRecycled) region.recycle()
        return scaled
    }
    val size = calculateImageOutputSize(source.width, source.height, targetWidth, targetHeight, scaleMode)
    return if (size.width == source.width && size.height == source.height) {
        source
    } else {
        Bitmap.createScaledBitmap(source, size.width, size.height, true)
    }
}
