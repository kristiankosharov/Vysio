package com.vysio.domain.usecase

import com.vysio.data.model.AiCall
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.data.model.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiHealthTest {
    private fun call(ms: Long, outcome: Outcome = Outcome.OK, feature: Feature = Feature.AGENT, eur: Double = 0.001) =
        AiCall(feature, "m", ms, outcome, eur = eur, at = ms)

    @Test fun p90SeesTheSlowTailTheAverageHides() {
        val calls = List(9) { call(600) } + call(5_000)
        assertEquals(1_040.0, calls.map { it.ms }.average(), 0.0)
        val h = health(calls)
        assertEquals(600L, h.p50Ms)
        assertEquals(600L, h.p90Ms) // nearest rank of 10: the 9th
        assertEquals(5_000L, health(calls + call(5_000)).p90Ms)
        assertTrue(health(calls + call(5_000)).worrying)
    }

    @Test fun aFewCallsNeverHideTheSlowOne() {
        assertEquals(5_663L, percentile(listOf(4_059L, 5_663L), 0.9)) // seen on the phone: two agent calls
        assertEquals(4_059L, percentile(listOf(4_059L, 5_663L), 0.5))
        assertEquals(5_875L, percentile(listOf(1L, 113L, 2_906L, 5_875L), 0.9))
        assertEquals(113L, percentile(listOf(1L, 113L, 2_906L, 5_875L), 0.5))
        assertEquals(7L, percentile(listOf(7L), 0.9))
    }

    @Test fun emptyAndBlockedCountAsNotOkButAreSplitOut() {
        val h = health(listOf(call(1), call(2, Outcome.EMPTY), call(3, Outcome.BLOCKED), call(4, Outcome.ERROR), call(5, Outcome.OVER_BUDGET)))
        assertEquals(0.8, h.failRate, 1e-9)
        assertEquals(listOf(1, 1, 1, 1), listOf(h.errors, h.empty, h.blocked, h.overBudget))
        assertEquals(0.005, h.eur, 1e-12)
    }

    @Test fun noCallsIsHealthy() {
        assertEquals(Health(), health(emptyList()))
        assertFalse(Health().worrying)
        assertEquals(0L, percentile(emptyList(), 0.9))
    }

    @Test fun theReportFiltersByFeatureNewestFirst() {
        val calls = listOf(call(10, feature = Feature.SNAP), call(20), call(30), call(40, Outcome.ERROR, Feature.SNAP))
        val all = healthReport(calls, emptyList(), null)
        assertEquals(listOf(Feature.SNAP, Feature.AGENT), all.features) // SNAP has 2, AGENT 2: first seen stays first
        assertEquals(listOf(40L, 30L, 20L, 10L), all.shown.map { it.ms })
        val snap = healthReport(calls, emptyList(), Feature.SNAP)
        assertEquals(listOf(40L, 10L), snap.shown.map { it.ms })
        assertEquals(0.5, snap.shownHealth.failRate, 1e-9)
        assertEquals(4, snap.overall.calls)
        assertEquals(0.0, snap.byFeature.toMap().getValue(Feature.AGENT).failRate, 0.0)
    }

    @Test fun feedbackIsCountedByReason() {
        val f = summarize(
            listOf(
                Feedback(Feature.AGENT, true),
                Feedback(Feature.AGENT, false, FeedbackReason.WRONG),
                Feedback(Feature.DESIGN_SCREEN, false, FeedbackReason.WRONG),
                Feedback(Feature.AGENT, false, FeedbackReason.TOO_LONG),
            )
        )
        assertEquals(1 to 3, f.up to f.down)
        assertEquals(listOf(FeedbackReason.WRONG to 2, FeedbackReason.TOO_LONG to 1), f.reasons)
    }
}
