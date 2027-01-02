package io.nuvia.design.ui

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import io.nuvia.design.core.ImageCacheKey
import io.nuvia.design.core.ImageLoadRequest
import io.nuvia.design.core.ImageLoadResult
import io.nuvia.design.core.ImageMemoryBudget
import io.nuvia.design.core.PrefetchCancellation
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BitmapOwnershipInstrumentedTest {
    @Test fun cancellationAndEvictionPreserveDeliveredBitmaps() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("bitmap-ownership", ".png", context.cacheDir)
        val source = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        try {
            file.outputStream().use { assertTrue(source.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val request = ImageLoadRequest(ImageCacheKey(file.toURI().toString(), 16, 16))
            val loader = AndroidBitmapImageLoader(context, ImageMemoryBudget(maxEntries = 1))
            val first = loader.use {
                val cancelled = PrefetchCancellation().apply { cancel() }
                assertSame(ImageLoadResult.Cancelled, it.load(request, cancelled))
                val bitmap = (it.load(request, PrefetchCancellation()) as ImageLoadResult.Ready<Bitmap>).value
                val cached = (it.load(request, PrefetchCancellation()) as ImageLoadResult.Ready<Bitmap>).value
                assertSame(bitmap, cached)
                assertSame(ImageLoadResult.Cancelled, it.load(request, cancelled))
                val other = request.copy(key = request.key.copy(targetWidthPx = 8, targetHeightPx = 8))
                assertTrue(it.load(other, PrefetchCancellation()) is ImageLoadResult.Ready<*>)
                assertFalse(bitmap.isRecycled)
                bitmap
            }
            assertFalse(first.isRecycled)
            first.getPixel(0, 0)
        } finally {
            source.recycle()
            file.delete()
        }
    }

    @Test fun cancellationAfterCachePublicationDoesNotRecycleConcurrentReader() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("bitmap-race", ".png", context.cacheDir)
        val source = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val published = CountDownLatch(1)
        val releaseProducer = CountDownLatch(1)
        val producerCancellation = PrefetchCancellation()
        val executor = Executors.newSingleThreadExecutor()
        val loader = AndroidBitmapImageLoader(context, ImageMemoryBudget(maxEntries = 1)) {
            published.countDown()
            check(releaseProducer.await(10, TimeUnit.SECONDS)) { "Reader did not complete" }
        }
        try {
            file.outputStream().use { assertTrue(source.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val request = ImageLoadRequest(ImageCacheKey(file.toURI().toString(), 16, 16))
            val producer = executor.submit<ImageLoadResult<Bitmap>> {
                loader.load(request, producerCancellation)
            }
            assertTrue("Producer must publish before cancellation", published.await(10, TimeUnit.SECONDS))
            // The producer is paused outside the cache lock. The second load
            // must read the published bitmap, not decode an independent one.
            val shared = (loader.load(request, PrefetchCancellation()) as ImageLoadResult.Ready<Bitmap>).value
            producerCancellation.cancel()
            releaseProducer.countDown()
            assertSame(ImageLoadResult.Cancelled, producer.get(10, TimeUnit.SECONDS))
            assertFalse(shared.isRecycled)
            shared.getPixel(0, 0)
        } finally {
            releaseProducer.countDown()
            executor.shutdownNow()
            loader.close()
            source.recycle()
            file.delete()
        }
    }
}
