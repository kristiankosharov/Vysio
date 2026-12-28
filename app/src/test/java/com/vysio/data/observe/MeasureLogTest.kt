package com.vysio.data.observe

import com.vysio.data.model.AiCall
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.data.model.Outcome
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkObject
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import sh.measure.android.Measure
import sh.measure.android.attributes.AttributeValue
import sh.measure.android.tracing.Span
import sh.measure.android.tracing.SpanStatus

/**
 * Day 26: what Measure receives. Measure is a static object, so it is the one thing mocked; the span records every
 * attribute and returns itself, like the real one.
 */
class MeasureLogTest {
    private val span = mockk<Span>(relaxed = true)
    private val spanName = slot<String>()
    private val events = mutableListOf<Pair<String, Map<String, Any?>>>()

    @Before fun fakeMeasure() {
        mockkObject(Measure)
        every { span.setAttribute(any<String>(), any<String>()) } returns span
        every { span.setAttribute(any<String>(), any<Int>()) } returns span
        every { span.setStatus(any()) } returns span
        every { Measure.startSpan(capture(spanName)) } returns span
        every { Measure.trackEvent(any(), any(), any()) } answers {
            @Suppress("UNCHECKED_CAST")
            val attrs = secondArg<Map<String, AttributeValue>>()
            events += firstArg<String>() to attrs.mapValues { it.value.value }
        }
    }

    @After fun realMeasure() = unmockkObject(Measure)

    private val ok = AiCall(Feature.ASK_NOTES, "gemini-3.5-flash-lite", 812, Outcome.OK, 296, 64, 100, 0.000231)

    @Test fun aCallIsASpanAndAnEventOfNumbers() {
        MeasureLog().start(Feature.ASK_NOTES)(ok)

        assertEquals("ai.ask_notes", spanName.captured)
        verifyOrder {
            span.setAttribute("model", "gemini-3.5-flash-lite")
            span.setAttribute("outcome", "OK")
            span.setAttribute("input_tokens", 296)
            span.setAttribute("output_tokens", 64)
            span.setStatus(SpanStatus.Ok)
            span.end()
        }
        val (name, attrs) = events.single()
        assertEquals("ai_call", name)
        assertEquals(
            mapOf(
                "feature" to "ask_notes", "model" to "gemini-3.5-flash-lite", "outcome" to "OK", "ms" to 812L,
                "input_tokens" to 296, "output_tokens" to 64, "cached_tokens" to 100, "eur_micros" to 231L, "error" to "none",
            ),
            attrs,
        )
    }

    @Test fun theSpanStartsBeforeTheCallAndFailuresAreErrors() {
        val end = MeasureLog().start(Feature.DESIGN_SCREEN)
        verify(exactly = 1) { Measure.startSpan("ai.design_screen") } // the clock runs while Gemini works
        verify(exactly = 0) { span.end() }

        end(AiCall(Feature.DESIGN_SCREEN, "m", 2_113, Outcome.ERROR, error = "ServerException"))
        verify { span.setStatus(SpanStatus.Error) }
        assertEquals("ServerException", events.single().second["error"])
        assertEquals("ERROR", events.single().second["outcome"])
    }

    @Test fun everyNotOkOutcomeIsAnError() {
        listOf(Outcome.EMPTY, Outcome.BLOCKED, Outcome.OVER_BUDGET).forEach {
            MeasureLog().start(Feature.AGENT)(AiCall(Feature.AGENT, "m", 1, it))
        }
        verify(exactly = 3) { span.setStatus(SpanStatus.Error) }
        assertEquals(listOf("EMPTY", "BLOCKED", "OVER_BUDGET"), events.map { it.second["outcome"] })
    }

    @Test fun feedbackIsALabelFromAFixedList() {
        val log = MeasureLog()
        log.feedback(Feedback(Feature.AGENT, false, FeedbackReason.NOT_IN_NOTES))
        log.feedback(Feedback(Feature.DESIGN_SCREEN, true))
        assertEquals(
            listOf(
                "ai_feedback" to mapOf("feature" to "agent", "helpful" to false, "why" to "not_in_notes"),
                "ai_feedback" to mapOf("feature" to "design_screen", "helpful" to true, "why" to "none"),
            ),
            events,
        )
    }

    @Test fun nothingSentHoldsUserText() {
        // An AiCall has no field for text, and the toolkit only ever stores an exception's type in error.
        val secret = "Dr. Mehta's clinic"
        MeasureLog().start(Feature.ASK_NOTES)(ok.copy(error = "IOException"))
        assertFalse(events.toString().contains(secret))
        assertFalse(AiCall::class.java.declaredFields.any { it.name in setOf("prompt", "answer", "text", "message") })
    }
}
