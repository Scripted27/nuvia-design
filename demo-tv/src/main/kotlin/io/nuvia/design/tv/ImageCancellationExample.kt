package io.nuvia.design.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.nuvia.design.core.ImageCacheKey
import io.nuvia.design.core.PrefetchCounters
import io.nuvia.design.ui.AndroidImagePipeline

/**
 * Compilable cancellation example for Amande (NUV-PIS-006).
 *
 * One scope per screen/grid: leaving composition closes the scope and cancels
 * every in-flight image load of that screen. No result is delivered after
 * cancellation and no partial entry enters the cache. Counters are readable
 * for diagnostics; the host owns URIs and decides what to display.
 */
@Composable
fun rememberImageCancellationExample(
    uris: List<String>,
    targetWidthPx: Int = 392,
    targetHeightPx: Int = 236,
    onCounters: (PrefetchCounters) -> Unit = {},
) {
    val context = LocalContext.current
    val pipeline = remember { AndroidImagePipeline(context) }
    // One scope per key set: when the list changes the old effect closes its
    // scope, so a remembered single scope would be reused closed and every
    // new request would be cancelled immediately (NUV-PIS-007 review fix).
    val scope = remember(uris, targetWidthPx, targetHeightPx) { pipeline.newScope() }
    DisposableEffect(scope) {
        uris.forEach { uri ->
            pipeline.request(
                key = ImageCacheKey(uri, targetWidthPx, targetHeightPx),
                scope = scope,
            )
        }
        onDispose {
            // Screen exit / fast scroll: cancel this screen's loads only.
            scope.close()
            onCounters(pipeline.counters())
        }
    }
    DisposableEffect(Unit) {
        onDispose { pipeline.close() }
    }
}
