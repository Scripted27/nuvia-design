package io.nuvia.design.ui

import io.nuvia.design.core.ImageLoadResult
import io.nuvia.design.core.PrefetchCancelledException
import io.nuvia.design.core.PrefetchLoadResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AndroidImagePipelineTest {
    @Test
    fun readyResultPreservesBitmapAndMeasuredAllocation() {
        assertEquals(
            PrefetchLoadResult.Ready("decoded", 4096L),
            ImageLoadResult.Ready("decoded", 64, 64, 4096L).toPrefetchLoadResult(),
        )
    }

    @Test
    fun emptyAndOfflineStatesRemainDistinct() {
        assertEquals(PrefetchLoadResult.Empty, ImageLoadResult.Empty.toPrefetchLoadResult())
        assertEquals(PrefetchLoadResult.Offline, ImageLoadResult.Offline.toPrefetchLoadResult())
    }

    @Test
    fun failedDecodePreservesReasonCode() {
        val result = ImageLoadResult.Failed("decode_failed").toPrefetchLoadResult()
        assertEquals("decode_failed", (result as PrefetchLoadResult.Failure).cause.message)
    }

    @Test
    fun cancellationPropagatesToExistingCoordinatorContract() {
        assertThrows(PrefetchCancelledException::class.java) {
            ImageLoadResult.Cancelled.toPrefetchLoadResult()
        }
    }
}
