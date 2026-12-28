package com.vysio.data.ai

import com.google.firebase.ai.type.GenerateContentResponse
import com.vysio.data.cost.CostMeter
import com.vysio.data.model.AiLog
import com.vysio.data.model.Feature
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Day 28: one door for every Gemini call in Vysio. Budget (Day 25), then the call, then its time, outcome and cost,
 * logged as numbers to Measure, the health screen and logcat (Day 26). Nothing calls generateContent or
 * sendMessage except inside [call]. The fence, the output check and the answer cache (Days 24 and 25) need
 * the notes, so they live one layer up, in AskNotesUseCase and DesignScreenUseCase.
 */
@Singleton
class AiToolkit internal constructor(
    private val meter: CostMeter,
    private val log: AiLog,
    private val now: () -> Long,
) {
    @Inject constructor(meter: CostMeter, log: AiLog) : this(meter, log, System::currentTimeMillis)

    suspend fun call(
        feature: Feature,
        model: String = ANSWER_MODEL,
        block: suspend () -> GenerateContentResponse,
    ): GenerateContentResponse = observed(feature, model, log, meter, now, block)
}
