package com.vysio.data.observe

import com.vysio.data.model.AiCall
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.data.model.Outcome
import com.vysio.data.repository.AiHealthRepositoryImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentCallsTest {
    private fun call(ms: Long) = AiCall(Feature.AGENT, "m", ms, Outcome.OK)

    @Test fun keepsOnlyTheLastCalls() = runTest {
        val recent = RecentCalls(3)
        (1L..5L).forEach { recent.start(Feature.AGENT)(call(it)) }
        assertEquals(listOf(3L, 4L, 5L), recent.all.first().map { it.ms })
    }

    @Test fun feedbackGoesToTheScreenAndToMeasure() = runTest {
        val recent = RecentCalls(3)
        val sent = mutableListOf<Feedback>()
        val repo = AiHealthRepositoryImpl(recent) { sent += it }
        val down = Feedback(Feature.AGENT, false, FeedbackReason.WRONG)
        repo.send(down)
        assertEquals(listOf(down), repo.observeFeedback().first())
        assertEquals(listOf(down), sent)
        assertEquals(emptyList<AiCall>(), repo.observeCalls().first())
    }
}
