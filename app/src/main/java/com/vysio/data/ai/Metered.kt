package com.vysio.data.ai

import com.google.firebase.ai.type.UsageMetadata
import com.vysio.data.cost.costOf
import com.vysio.data.model.CallCost
import com.vysio.data.model.Feature

/** Thinking tokens are billed as output, so they are counted with the answer. */
fun UsageMetadata.cost(feature: Feature, model: String): CallCost =
    costOf(feature, model, promptTokenCount, cachedContentTokenCount, (candidatesTokenCount ?: 0) + thoughtsTokenCount)
