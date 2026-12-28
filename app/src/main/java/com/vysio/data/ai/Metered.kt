package com.vysio.data.ai

import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.UsageMetadata
import com.vysio.data.cost.CostMeter
import com.vysio.data.cost.costOf
import com.vysio.data.model.CallCost
import com.vysio.data.model.Feature

/** Thinking tokens are billed as output, so they are counted with the answer. */
fun UsageMetadata.cost(feature: Feature, model: String): CallCost =
    costOf(feature, model, promptTokenCount, cachedContentTokenCount, (candidatesTokenCount ?: 0) + thoughtsTokenCount)

/** Check the budget, make the call, record what it cost. Throws [com.vysio.data.model.OverBudget] before a call it can't pay for. */
suspend fun CostMeter.metered(
    feature: Feature,
    model: String = ANSWER_MODEL,
    call: suspend () -> GenerateContentResponse,
): GenerateContentResponse {
    check(feature) // stop before the call, not after
    return call().also { reply -> reply.usageMetadata?.let { record(it.cost(feature, model)) } }
}
