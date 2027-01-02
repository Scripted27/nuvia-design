package io.nuvia.design.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HeroContractsTest {
    private fun item(id: String) = HeroItem(id, HeroArtwork("art-$id", "asset://$id"), "Title $id")

    @Test fun scrollAlphaIsFullyVisibleAtRestAndNeverFallsBelowFloor() {
        assertEquals(1f, HeroScrollPolicy.alpha(0f, 100f))
        assertEquals(0.35f, HeroScrollPolicy.alpha(100f, 100f))
        assertEquals(0.35f, HeroScrollPolicy.alpha(10_000f, 100f))
        assertTrue(HeroScrollPolicy.alpha(Float.NaN, 100f) > 0f)
        assertEquals(1f, HeroScrollPolicy.alpha(1f, 0f))
    }

    @Test fun parallaxFactorAndOffsetAreBounded() {
        assertEquals(40f, HeroParallaxPolicy.offset(1_000f, 9f, 40f))
        assertEquals(-40f, HeroParallaxPolicy.offset(1_000f, -9f, 40f))
        assertEquals(0f, HeroParallaxPolicy.offset(Float.NaN, 0.4f, 40f))
        assertEquals(0.4f, HeroParallaxPolicy.MAX_FACTOR)
    }

    @Test fun motionDefaultsAndConstrainedHardwarePolicyAreStable() {
        val tokens = HeroMotionTokens()
        assertEquals(8_000L, tokens.rotationIntervalMs)
        assertEquals(700L, tokens.crossfadeDurationMs)
        assertFalse(tokens.forConstrainedHardware().expensiveEffectsEnabled)
    }

    @Test fun rotationUsesEightSecondHoldAndSevenHundredMillisecondCrossfade() {
        val machine = HeroRotationMachine()
        assertEquals(0, machine.advance(7_999L, 3).currentIndex)
        val fading = machine.advance(1L, 3)
        assertTrue(fading.isCrossfading)
        assertEquals(0f, fading.crossfadeProgress)
        assertEquals(0.5f, machine.advance(350L, 3).crossfadeProgress)
        assertEquals(1, machine.advance(350L, 3).currentIndex)
    }

    @Test fun pauseAndReduceMotionPreventArtworkRotation() {
        val paused = HeroRotationMachine()
        assertEquals(0, paused.advance(30_000L, 3, paused = true).currentIndex)
        val reduced = HeroRotationMachine(HeroMotionTokens(reduceMotion = true))
        assertEquals(0, reduced.advance(30_000L, 3).currentIndex)
    }

    @Test fun rotationHasNoFocusMutationAndHandlesEmptyOrSingleItem() {
        val machine = HeroRotationMachine()
        assertEquals(HeroRotationSnapshot(0, 0, 0f, false), machine.advance(20_000L, 0))
        assertFalse(machine.advance(20_000L, 1).isCrossfading)
    }

    @Test fun heroReadyStateIsCappedAtEightAndRequiresValidSelection() {
        assertEquals(8, HeroContentState.Ready((1..8).map { item("$it") }).items.size)
        assertFailsForNineItems()
    }

    private fun assertFailsForNineItems() {
        try {
            HeroContentState.Ready((1..9).map { item("$it") })
            error("Expected the nine-item state to be rejected")
        } catch (_: IllegalArgumentException) { }
    }

    @Test fun childProfileBlocksExternalSourceBeforeInvocation() {
        var calls = 0
        val external = source("external", external = true) { calls++; listOf(item("remote")) }
        val result = HeroSourcePipeline(listOf(external)).load(HeroContentPolicy(childProfile = true, externalSourcesOptIn = true))
        assertEquals(0, calls)
        assertEquals(HeroSourceCloseReason.CHILD_PROFILE_BLOCKED, result.metrics.sources.single().closeReason)
        assertEquals(1, result.metrics.skippedSources)
    }

    @Test fun externalSourceRequiresExplicitOptIn() {
        var calls = 0
        val external = source("remote", external = true) { calls++; listOf(item("remote")) }
        HeroSourcePipeline(listOf(external)).load(HeroContentPolicy())
        assertEquals(0, calls)
    }

    @Test fun offlinePolicyBlocksNetworkSourceBeforeInvocationButAllowsLocalFallback() {
        var networkCalls = 0
        var localCalls = 0
        val network = source("network", requiresNetwork = true) { networkCalls++; listOf(item("net")) }
        val local = source("local") { localCalls++; listOf(item("local")) }
        val result = HeroSourcePipeline(listOf(network, local)).load(HeroContentPolicy(online = false))
        assertEquals(0, networkCalls)
        assertEquals(1, localCalls)
        assertIs<HeroContentState.Ready>(result.state)
        assertEquals(HeroSourceCloseReason.OFFLINE_NETWORK_BLOCKED, result.metrics.sources.first().closeReason)
    }

    @Test fun cascadeRecordsInvocationsAcceptedCountsAndCloseReasons() {
        val first = source("empty") { emptyList() }
        val second = source("fallback") { listOf(item("a"), item("b")) }
        val result = HeroSourcePipeline(listOf(first, second)).load(HeroContentPolicy())
        assertEquals(2, result.metrics.invokedSources)
        assertEquals(2, result.metrics.acceptedItems)
        assertEquals(HeroSourceCloseReason.EMPTY, result.metrics.sources[0].closeReason)
        assertEquals(HeroSourceCloseReason.ACCEPTED, result.metrics.sources[1].closeReason)
    }

    @Test fun cascadeStopsInvokingSourcesOnceEightItemsAreAccepted() {
        var laterCalls = 0
        val first = source("first") { (1..8).map { item("$it") } }
        val later = source("later") { laterCalls++; listOf(item("later")) }
        val result = HeroSourcePipeline(listOf(first, later)).load(HeroContentPolicy())
        assertEquals(8, (result.state as HeroContentState.Ready).items.size)
        assertEquals(0, laterCalls)
        assertEquals(HeroSourceCloseReason.ITEM_LIMIT_REACHED, result.metrics.sources.last().closeReason)
    }

    @Test fun cancellationPreventsNextSourceInvocation() {
        val cancellation = HeroSourceCancellation()
        var laterCalls = 0
        val first = source("first") { cancellation.cancel(); listOf(item("one")) }
        val later = source("later") { laterCalls++; listOf(item("two")) }
        val result = HeroSourcePipeline(listOf(first, later)).load(HeroContentPolicy(), cancellation)
        assertEquals(0, laterCalls)
        assertIs<HeroContentState.Cancelled>(result.state)
        assertEquals(HeroSourceCloseReason.CANCELLED, result.metrics.sources.last().closeReason)
    }

    @Test fun memoryBudgetOnlyPrefetchesCurrentAndNextAndIsBounded() {
        val budget = HeroMemoryBudget(maxCacheBytes = 1_000, maxCacheEntries = 4, maxPrefetchItems = 2)
        assertEquals(listOf(3, 4), budget.prefetchIndices(3, 8))
        assertEquals(0, HeroMemoryBudget(maxPrefetchItems = 0).prefetchIndices(0, 3).size)
        assertEquals(1, HeroMemoryBudget(maxPrefetchItems = 1).prefetchIndices(0, 3).size)
    }

    private fun source(
        id: String,
        external: Boolean = false,
        requiresNetwork: Boolean = false,
        loader: () -> List<HeroItem>,
    ) = object : HeroSource {
        override val id = id
        override val external = external
        override val requiresNetwork = requiresNetwork
        override fun load(request: HeroSourceRequest, cancellation: HeroSourceCancellation) = loader().take(request.maxItems)
    }
    @Test fun aggregateCascadeDeduplicatesItemsAcrossSourcesAndPreservesOrder() {
        val first = source("first") { listOf(item("a"), item("b")) }
        val second = source("second") { listOf(item("a"), item("c")) }

        val result = HeroSourcePipeline(
            listOf(first, second),
            strategy = HeroSourceStrategy.AGGREGATE,
        ).load(HeroContentPolicy())

        val ready = assertIs<HeroContentState.Ready>(result.state)
        assertEquals(listOf("a", "b", "c"), ready.items.map { it.id })
        assertEquals(1, result.metrics.sources[1].acceptedCount)
        assertEquals(2, result.metrics.sources[1].returnedCount)
    }

    @Test fun firstAcceptedStrategyFallsThroughEmptySourcesThenStops() {
        var thirdCalls = 0
        val empty = source("empty") { emptyList() }
        val accepted = source("accepted") { listOf(item("chosen")) }
        val later = source("later") { thirdCalls++; listOf(item("ignored")) }

        val result = HeroSourcePipeline(
            listOf(empty, accepted, later),
            strategy = HeroSourceStrategy.FIRST_ACCEPTED,
        ).load(HeroContentPolicy())

        val ready = assertIs<HeroContentState.Ready>(result.state)
        assertEquals(listOf("chosen"), ready.items.map { it.id })
        assertEquals(0, thirdCalls)
        assertEquals(HeroSourceCloseReason.STRATEGY_SATISFIED, result.metrics.sources.last().closeReason)
        assertFalse(result.metrics.sources.last().invoked)
    }

    @Test fun aggregateStrategyRemainsTheDefault() {
        val first = source("first") { listOf(item("a")) }
        val second = source("second") { listOf(item("b")) }
        val result = HeroSourcePipeline(listOf(first, second)).load(HeroContentPolicy())

        assertEquals(listOf("a", "b"), assertIs<HeroContentState.Ready>(result.state).items.map { it.id })
        assertEquals(2, result.metrics.invokedSources)
    }

    @Test fun heroInteractionKeepsEditorialArtworkAndActionFocusIndependent() {
        val state = HeroInteractionState(
            selectedItemId = "editorial-item",
            displayedArtworkId = "rotated-artwork",
            focusedActionId = "play-action",
        )

        assertEquals("editorial-item", state.selectedItemId)
        assertEquals("rotated-artwork", state.displayedArtworkId)
        assertEquals("play-action", state.focusedActionId)
        val rotated = state.copy(displayedArtworkId = "next-artwork")
        assertEquals("editorial-item", rotated.selectedItemId)
        assertEquals("next-artwork", rotated.displayedArtworkId)
        assertEquals("play-action", rotated.focusedActionId)
    }

    @Test fun heroInteractionRejectsBlankIdentityValues() {
        try {
            HeroInteractionState(selectedItemId = " ")
            error("Expected blank selected item identity to be rejected")
        } catch (_: IllegalArgumentException) { }
        try {
            HeroInteractionState(focusedActionId = "")
            error("Expected blank focused action identity to be rejected")
        } catch (_: IllegalArgumentException) { }
    }

 
    @Test fun aggregatePipelinePublishesProgressiveSnapshotsBeforeFinalReady() {
        val first = source("first") { listOf(item("a")) }
        val second = source("second") { listOf(item("b")) }
        val updates = mutableListOf<HeroContentState.PartiallyReady>()

        val result = HeroSourcePipeline(listOf(first, second)).load(
            HeroContentPolicy(),
            onProgress = { updates += it },
        )

        assertEquals(1, updates.size)
        assertEquals(listOf("a"), updates.single().items.map { it.id })
        assertEquals(1, updates.single().remainingSourceCount)
        assertIs<HeroContentState.Ready>(result.state)
        assertEquals(listOf("a", "b"), (result.state as HeroContentState.Ready).items.map { it.id })
    }

    @Test fun progressiveSnapshotsAreStableAndSkipEmptyOrDuplicateOnlySources() {
        val first = source("first") { listOf(item("a")) }
        val duplicate = source("duplicate") { listOf(item("a")) }
        val last = source("last") { listOf(item("b")) }
        val updates = mutableListOf<HeroContentState.PartiallyReady>()

        HeroSourcePipeline(listOf(first, duplicate, last)).load(
            HeroContentPolicy(),
            onProgress = { updates += it },
        )

        assertEquals(1, updates.size)
        assertEquals(listOf("a"), updates.single().items.map { it.id })
        assertEquals(2, updates.single().remainingSourceCount)
    }

    @Test fun firstAcceptedStrategyDoesNotPublishAnAggregatePartialState() {
        val first = source("first") { listOf(item("a")) }
        val later = source("later") { listOf(item("b")) }
        val updates = mutableListOf<HeroContentState.PartiallyReady>()

        HeroSourcePipeline(
            listOf(first, later),
            strategy = HeroSourceStrategy.FIRST_ACCEPTED,
        ).load(HeroContentPolicy(), onProgress = { updates += it })

        assertTrue(updates.isEmpty())
    }

    @Test fun partiallyReadyStateRejectsEmptyOversizedAndInvalidSnapshots() {
        assertFailsWith<IllegalArgumentException> {
            HeroContentState.PartiallyReady(emptyList(), remainingSourceCount = 1)
        }
        assertFailsWith<IllegalArgumentException> {
            HeroContentState.PartiallyReady((1..9).map { item("$it") }, remainingSourceCount = 1)
        }
        assertFailsWith<IllegalArgumentException> {
            HeroContentState.PartiallyReady(listOf(item("a")), selectedIndex = 1, remainingSourceCount = 1)
        }
        assertFailsWith<IllegalArgumentException> {
            HeroContentState.PartiallyReady(listOf(item("a")), remainingSourceCount = 0)
        }
    }

}
