package com.vysio.data.ai

import com.google.firebase.ai.GenerativeModel
import com.vysio.data.cost.CostMeter
import com.vysio.data.model.Feature
import com.vysio.di.NotesAnswerModel
import javax.inject.Inject
import javax.inject.Singleton

/** Sends one prompt (sources first, question last) and returns the JSON text. Firebase is touched on the first call. */
@Singleton
class GeminiNotesAnswerer @Inject constructor(
    @param:NotesAnswerModel private val model: dagger.Lazy<GenerativeModel>,
    private val meter: CostMeter,
) {
    suspend fun ask(prompt: String, feature: Feature): String =
        meter.metered(feature) { model.get().generateContent(prompt) }.text.orEmpty()
}
