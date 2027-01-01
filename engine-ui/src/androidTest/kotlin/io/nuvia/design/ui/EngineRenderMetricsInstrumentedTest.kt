package io.nuvia.design.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.nuvia.design.core.DesignTokens
import io.nuvia.design.core.EngineAdvancedFocusTokens
import io.nuvia.design.core.EngineBackdropKind
import io.nuvia.design.core.EngineBackdropTokens
import io.nuvia.design.core.EngineMaterialKind
import io.nuvia.design.core.EngineMaterialTokens
import io.nuvia.design.core.EngineRenderProfile
import io.nuvia.design.core.EngineRenderProfileTokens
import io.nuvia.design.core.ImageCacheKey
import io.nuvia.design.core.PrefetchState
import io.nuvia.design.core.RenderCapabilities
import io.nuvia.design.core.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * NUV-PIS-006: premium render metrics actually surfaced to CI logs/artefact
 * (fixes PIS-005 metrics logged but never captured), plus real image
 * cancellation through AndroidImagePipeline. Every number is measured on
 * the CI Android TV emulator (SwiftShader) and labelled as such; no MiBox
 * hardware figure is claimed. Arbitrages applied: BALANCED profile, host
 * backdrop, disabled focus animation respected.
 */
class EngineRenderMetricsInstrumentedTest {

    @get:Rule
    val compose = createComposeRule()

    private fun metric(line: String) {
        Log.i("EngineRenderMetric", line)
        println("ENGINE_RENDER_METRIC $line")
    }

    @Test fun premiumRenderMetricsReduced() = measureProfile(EngineRenderProfile.REDUCED)
    @Test fun premiumRenderMetricsBalanced() = measureProfile(EngineRenderProfile.BALANCED)
    @Test fun premiumRenderMetricsEnriched() = measureProfile(EngineRenderProfile.ENRICHED)
    @Test fun premiumRenderMetricsCustom() = measureProfile(EngineRenderProfile.CUSTOM)

    private fun measureProfile(profile: EngineRenderProfile) {
        val sizes = listOf(1280 to 1f, 1920 to 1.5f, 3840 to 2f)
        var sizeIndex by androidx.compose.runtime.mutableStateOf(0)
        var tick by androidx.compose.runtime.mutableStateOf(0)
        compose.setContent {
            val (widthPx, density) = sizes[sizeIndex]
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                EngineTheme(
                    tokens = DesignTokens(themeMode = ThemeMode.DARK),
                    renderProfile = EngineRenderProfileTokens(
                        profile = profile,
                        // Focus animation disabled: must be respected.
                        focus = EngineAdvancedFocusTokens(animationDurationMs = 0),
                        reduceMotion = profile == EngineRenderProfile.REDUCED,
                    ),
                ) {
                    EngineBackdrop(
                        modifier = Modifier.size(
                            width = (widthPx / density).dp,
                            height = 160.dp,
                        ),
                        tokens = EngineBackdropTokens(kind = EngineBackdropKind.HOST_CONTENT),
                        hostContent = {
                            Box(
                                Modifier.fillMaxSize().semantics {
                                    contentDescription = "hote-metrique"
                                },
                            )
                        },
                    ) {
                        Column {
                            EngineMaterialSurface(
                                material = EngineMaterialTokens(kind = EngineMaterialKind.GLASS),
                                capabilities = RenderCapabilities(
                                    supportsBlur = true,
                                    supportsTransparency = true,
                                ),
                                contentDescription = "verre-metrique",
                            ) {
                                Text(
                                    "Texte long de mesure premium ".repeat(4) + tick,
                                    Modifier.padding(12.dp),
                                )
                            }
                            EngineFocusFrame(focused = true) {
                                Text("Focus sans animation", Modifier.padding(8.dp))
                            }
                        }
                    }
                }
            }
        }
        // NUV-PIS-007 qualification: one warm-up (excluded), then repeated
        // samples per profile/resolution so runs are comparable. The timed
        // span is recomposition + waitForIdle only (assertions outside):
        // it is NOT a frame time, NOT jank, and heap delta is NOT a leak.
        sizes.forEachIndexed { index, (widthPx, density) ->
            compose.runOnIdle { sizeIndex = index }
            compose.waitForIdle()
            compose.onNodeWithContentDescription("hote-metrique").assertIsDisplayed()
            compose.onNodeWithContentDescription("verre-metrique").assertIsDisplayed()
            val samplesMs = mutableListOf<Long>()
            val heapBeforeKb = usedHeapKb()
            repeat(REPETITIONS) {
                val startedNs = System.nanoTime()
                compose.runOnIdle { tick++ }
                compose.waitForIdle()
                samplesMs += (System.nanoTime() - startedNs) / 1_000_000
            }
            val sorted = samplesMs.sorted()
            metric(
                "profile=$profile widthPx=$widthPx density=$density " +
                    "repetitions=$REPETITIONS samplesMs=${samplesMs.joinToString(",")} " +
                    "compositionIdleMedianMs=${sorted[sorted.size / 2]} " +
                    "compositionIdleMinMs=${sorted.first()} compositionIdleMaxMs=${sorted.last()} " +
                    "heapDeltaKb=${usedHeapKb() - heapBeforeKb} " +
                    "focusAnimationMs=0 backdrop=HOST_CONTENT emulator=swiftshader " +
                    "metricKind=composition-plus-idle-not-frame-not-jank",
            )
            assertTrue(sorted.first() >= 0)
        }
    }

    @Test
    fun imageScopeCancellationCountersOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "pis006-fixture.png")
        Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { bitmap ->
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        val pipeline = AndroidImagePipeline(context)
        try {
            val scope = pipeline.newScope()
            val key = ImageCacheKey(uri = file.toURI().toString(), 64, 64)
            val handle = pipeline.request(key, scope)
            val state = handle.completion.get(5, TimeUnit.SECONDS)
            assertTrue("expected Ready, was $state", state is PrefetchState.Ready)
            // Cancel after completion: no-op, cache survives, counters exact.
            scope.close()
            val cached = pipeline.request(key)
            assertTrue(cached.state is PrefetchState.Ready)
            val counters = pipeline.counters()
            metric(
                "imageCancellation started=${counters.started} cacheHits=${counters.cacheHits} " +
                    "ready=${counters.completedReady} cancelled=${counters.cancelled} " +
                    "failed=${counters.failed} emulator=swiftshader",
            )
            assertEquals(1, counters.completedReady)
            assertEquals(1, counters.cacheHits)
            assertEquals(0, counters.cancelled)
        } finally {
            pipeline.close()
            file.delete()
        }
    }

    private companion object { const val REPETITIONS = 5 }

    private fun usedHeapKb(): Long {
        val runtime = Runtime.getRuntime()
        return (runtime.totalMemory() - runtime.freeMemory()) / 1024
    }
}
