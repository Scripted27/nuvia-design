package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class ImageLoadingContractsTest {
    @Test fun cacheKeyUsesDecodeVariantButNotRequestPriority() {
        val key = ImageCacheKey("asset://poster", 640, 360, ImageScaleMode.CROP)
        val visible = ImageLoadRequest(key, priority = ImageLoadPriority.VISIBLE)
        val focused = visible.copy(priority = ImageLoadPriority.FOCUSED)
        assertEquals(visible.key, focused.key)
        assertEquals(ImageLoadPriority.VISIBLE, visible.priority)
        assertEquals(ImageLoadPriority.FOCUSED, focused.priority)
    }

    @Test fun cacheKeySeparatesUriSizeAndScaleVariants() {
        val base = ImageCacheKey("asset://poster", 640, 360, ImageScaleMode.CROP)
        assertFalse(base == base.copy(targetWidthPx = 1280))
        assertFalse(base == base.copy(targetHeightPx = 720))
        assertFalse(base == base.copy(scaleMode = ImageScaleMode.FIT))
        assertFalse(base == base.copy(uri = "asset://other"))
    }

    @Test fun imageRequestDefaultsToVisibleNetworkAndDefaultCache() {
        val request = ImageLoadRequest(ImageCacheKey("asset://poster", 320, 180))
        assertEquals(ImageLoadPriority.VISIBLE, request.priority)
        assertEquals(ImageNetworkPolicy.ALLOW, request.networkPolicy)
        assertEquals(ImageCachePolicy.DEFAULT, request.cachePolicy)
    }

    @Test fun decodedImageRejectsInvalidDimensionsAndByteCounts() {
        assertFailsWith<IllegalArgumentException> {
            ImageLoadResult.Ready("image", 0, 100, 1)
        }
        assertFailsWith<IllegalArgumentException> {
            ImageLoadResult.Ready("image", 100, 100, -1)
        }
    }

    @Test fun imageMemoryBudgetBoundsDecodedEntriesAndConcurrency() {
        val budget = ImageMemoryBudget(maxDecodedBytes = 1_000, maxEntries = 2, maxConcurrentDecodes = 2)
        assertTrue(budget.canCache(1_000))
        assertFalse(budget.canCache(1_001))
        assertFalse(budget.canCache(-1))
        assertFalse(ImageMemoryBudget(maxEntries = 0).canCache(1))
        assertFailsWith<IllegalArgumentException> { ImageMemoryBudget(maxConcurrentDecodes = 0) }
    }

    @Test fun imageLoadOutcomesArePlatformNeutralAndExplicit() {
        assertIs<ImageLoadResult.Empty>(ImageLoadResult.Empty)
        assertIs<ImageLoadResult.Offline>(ImageLoadResult.Offline)
        assertIs<ImageLoadResult.Cancelled>(ImageLoadResult.Cancelled)
        assertEquals("decode_failed", (ImageLoadResult.Failed("decode_failed")).reasonCode)
        assertIs<ImageLoadResult.Ready<String>>(ImageLoadResult.Ready("decoded", 320, 180, 230_400))
    }
}
