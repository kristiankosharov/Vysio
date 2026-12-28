package com.vysio.data.observe

import com.vysio.data.model.AiCall
import com.vysio.data.model.AiLog
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.Outcome
import sh.measure.android.Measure
import sh.measure.android.attributes.AttributesBuilder
import sh.measure.android.tracing.SpanStatus

/** "ai.ask_notes": a span name and a feature label Measure can filter on. */
val Feature.wire: String get() = name.lowercase()

/**
 * A span for the time, so a call shows inside the tap that caused it, and an ai_call event with every
 * number as an attribute, to count and filter. Only built when Measure has a key (see VysioApp).
 */
class MeasureLog : AiLog {
    override fun start(feature: Feature): (AiCall) -> Unit {
        val span = Measure.startSpan("ai.${feature.wire}")
        return { call ->
            span.setAttribute("model", call.model)
                .setAttribute("outcome", call.outcome.name)
                .setAttribute("input_tokens", call.inputTokens)
                .setAttribute("output_tokens", call.outputTokens)
                .setStatus(if (call.outcome == Outcome.OK) SpanStatus.Ok else SpanStatus.Error)
                .end()
            Measure.trackEvent(
                "ai_call",
                AttributesBuilder()
                    .put("feature", call.feature.wire)
                    .put("model", call.model)
                    .put("outcome", call.outcome.name)
                    .put("ms", call.ms)
                    .put("input_tokens", call.inputTokens)
                    .put("output_tokens", call.outputTokens)
                    .put("cached_tokens", call.cachedTokens)
                    .put("eur_micros", (call.eur * 1_000_000).toLong())
                    .put("error", call.error ?: "none") // a type, never a message: messages can hold user text
                    .build(),
                null,
            )
        }
    }

    /** The cheapest eval you'll ever run. A label from a fixed list, never the question or the answer. */
    fun feedback(f: Feedback) = Measure.trackEvent(
        "ai_feedback",
        AttributesBuilder()
            .put("feature", f.feature.wire)
            .put("helpful", f.helpful)
            .put("why", f.why?.wire ?: "none")
            .build(),
        null,
    )
}
