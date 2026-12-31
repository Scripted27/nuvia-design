package io.nuvia.design.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HeroBannerTest {
    @Test fun artworkRemainsFullyVisibleAtRest() {
        assertEquals(1f, heroBannerAlpha(0f, 200f), 0f)
    }

    @Test fun scrollFadeNeverMakesHeroArtworkDisappear() {
        assertEquals(0.35f, heroBannerAlpha(10_000f, 200f), 0f)
    }

    @Test fun invalidFadeGeometryKeepsRestingArtworkVisible() {
        assertEquals(1f, heroBannerAlpha(0.5f, 0f), 0f)
        assertEquals(1f, heroBannerAlpha(Float.NaN, 200f), 0f)
    }

    @Test fun artworkRotationWrapsWithoutChangingItemCount() {
        assertEquals(1, nextHeroArtworkIndex(0, 3))
        assertEquals(0, nextHeroArtworkIndex(2, 3))
        assertEquals(0, nextHeroArtworkIndex(4, 0))
    }
}
