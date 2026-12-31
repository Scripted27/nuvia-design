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

    @Test fun cropFillsTargetBoundsAndPreservesAspectRatio() {
        assertEquals(
            ImageOutputSize(1280, 1280),
            calculateImageOutputSize(1000, 1000, 1280, 720, ImageScaleMode.CROP),
        )
    }

    @Test fun fillBoundsUsesExactRequestedDimensions() {
        assertEquals(
            ImageOutputSize(640, 360),
            calculateImageOutputSize(1920, 1080, 640, 360, ImageScaleMode.FILL_BOUNDS),
        )
    }
}
