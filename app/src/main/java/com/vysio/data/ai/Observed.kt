package com.vysio.data.ai

import android.util.Log
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.ResponseStoppedException
import com.vysio.data.cost.CostMeter
import com.vysio.data.model.AiCall
import com.vysio.data.model.AiLog
import com.vysio.data.model.Feature
import com.vysio.data.model.OverBudget
import com.vysio.data.model.Outcome
import kotlinx.coroutines.CancellationException

/** Numbers and labels only, so it is safe in logcat: `ASK_NOTES gemini-3.5-flash-lite OK 812 ms, in 296 out 64, €0.000231`. */
fun AiCall.line(): String =
    "${feature.name} $model $outcome $ms ms, in $inputTokens (cached $cachedTokens) out $outputTokens, €${"%.6f".format(eur)}" +
        (error?.let { ", $it" } ?: "")

/** Logcat, tag "Ai": what the emulator test reads. */
val logcatLog = AiLog { { call -> Log.i("Ai", call.line()) } }

/**
 * Day 26's observed(): budget check, the call, its time, its outcome and its cost, for every Gemini call in Vysio.
 * A failure is logged by its type only, then thrown again, so the screen can still show it.
 * A reply with tool calls and no text is OK: that's the agent asking for a tool.
 */
suspend fun observed(
    feature: Feature,
    model: String,
    log: AiLog,
    meter: CostMeter?,
    now: () -> Long = System::currentTimeMillis,
    call: suspend () -> GenerateContentResponse,
): GenerateContentResponse {
    val finish = log.start(feature)
    val start = now()
    suspend fun done(outcome: Outcome, reply: GenerateContentResponse? = null, error: String? = null) {
        val u = reply?.usageMetadata
        val cost = u?.cost(feature, model)
        val end = now()
        finish(
            AiCall(
                feature, model, end - start, outcome,
                inputTokens = cost?.input ?: 0,
                outputTokens = cost?.output ?: 0,
                cachedTokens = cost?.cached ?: 0,
                eur = cost?.eur ?: 0.0,
                error = error,
                at = end,
            )
        )
        if (cost != null) meter?.record(cost)
    }
    try {
        meter?.check(feature) // stop before the call, not after
        val reply = call()
        val outcome = when {
            reply.promptFeedback?.blockReason != null -> Outcome.BLOCKED
            reply.text.isNullOrBlank() && reply.functionCalls.isEmpty() -> Outcome.EMPTY
            else -> Outcome.OK
        }
        done(outcome, reply)
        return reply
    } catch (e: CancellationException) {
        throw e
    } catch (e: OverBudget) {
        done(Outcome.OVER_BUDGET, error = "budget")
        throw e
    } catch (e: PromptBlockedException) {
        done(Outcome.BLOCKED, error = e::class.simpleName)
        throw e
    } catch (e: ResponseStoppedException) {
        // Stopped part-way: the tokens were still billed. Too long is a failure of ours, not a safety block.
        val tooLong = e.response.candidates.firstOrNull()?.finishReason == FinishReason.MAX_TOKENS
        done(if (tooLong) Outcome.ERROR else Outcome.BLOCKED, e.response, e::class.simpleName)
        throw e
    } catch (e: Exception) {
        done(Outcome.ERROR, error = e::class.simpleName) // the type, not the message: it can hold user text
        throw e
    }
}
