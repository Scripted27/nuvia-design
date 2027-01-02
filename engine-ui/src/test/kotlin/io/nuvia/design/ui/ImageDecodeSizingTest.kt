package io.nuvia.design.ui

import io.nuvia.design.core.ImageScaleMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageDecodeSizingTest {
    @Test fun sampleSizeNeverDecodesBelowRequestedBounds() {
        assertEquals(4, calculateImageSampleSize(4000, 2000, 800, 400))
        assertEquals(1, calculateImageSampleSize(640, 360, 1280, 720))
    }

    @Test fun fitPreservesAspectRatioWithoutUpscaling() {
        assertEquals(
            ImageOutputSize(1280, 720),
            calculateImageOutputSize(1920, 1080, 1280, 720, ImageScaleMode.FIT),
        )
        assertEquals(
            ImageOutputSize(320, 180),
            calculateImageOutputSize(320, 180, 640, 360, ImageScaleMode.FIT),
        )
    }

    @Test fun cropDeliversExactlyTargetBoundsWithoutGiantIntermediate() {
        // Regression: CROP used to return the pre-crop scaled size, so a
        // panoramic source allocated an aspect-mismatch intermediate.
        assertEquals(
            ImageOutputSize(1280, 720),
            calculateImageOutputSize(1000, 1000, 1280, 720, ImageScaleMode.CROP),
        )
        assertEquals(
            ImageOutputSize(800, 400),
            calculateImageOutputSize(100_000, 100, 800, 400, ImageScaleMode.CROP),
        )
    }

    @Test fun panoramicSourceSamplingBoundsDecodedPixels() {
        // Regression D17: height below target disabled sampling entirely and
        // a 100000x100 source decoded at full size (40 MB) for an 800x400 slot.
        val sample = calculateImageSampleSize(100_000, 100, 800, 400)
        val decodedPixels = ((100_000 + sample - 1) / sample).toLong() *
            ((100 + sample - 1) / sample).toLong()
        assertEquals(true, decodedPixels <= 800L * 400L * 4L)
    }

    @Test fun byteBudgetBoundsDecodedPixelsBelowTarget() {
        // 1 MiB budget => at most 262144 ARGB pixels, even for a 4K target.
        val sample = calculateImageSampleSize(
            3840, 2160, 3840, 2160,
            maxDecodedPixels = 1024L * 1024L / 4L,
        )
        val decodedPixels = ((3840 + sample - 1) / sample).toLong() *
            ((2160 + sample - 1) / sample).toLong()
        assertEquals(true, decodedPixels <= 262_144L)
    }

    @Test fun extremeSourceSamplingTerminatesBounded() {
        val sample = calculateImageSampleSize(Int.MAX_VALUE, Int.MAX_VALUE, 800, 400)
        val decodedPixels = ((Int.MAX_VALUE.toLong() + sample - 1) / sample) *
            ((Int.MAX_VALUE.toLong() + sample - 1) / sample)
        assertEquals(true, decodedPixels <= 800L * 400L * 4L)
    }

    @Test fun fillBoundsUsesExactRequestedDimensions() {
        assertEquals(
            ImageOutputSize(640, 360),
            calculateImageOutputSize(1920, 1080, 640, 360, ImageScaleMode.FILL_BOUNDS),
        )
    }
}
