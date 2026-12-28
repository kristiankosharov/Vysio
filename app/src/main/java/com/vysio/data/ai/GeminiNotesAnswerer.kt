package com.vysio.data.ai

import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.GenerateContentResponse
import com.vysio.data.model.Feature
import com.vysio.di.NotesAnswerModel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends one prompt (sources first, question last) through the [toolkit] and returns the JSON text.
 * Firebase is touched on the first call; tests pass a fake [generate].
 */
@Singleton
class GeminiNotesAnswerer internal constructor(
    private val toolkit: AiToolkit,
    private val generate: suspend (String) -> GenerateContentResponse,
) {
    @Inject constructor(
        @NotesAnswerModel model: dagger.Lazy<GenerativeModel>,
        toolkit: AiToolkit,
    ) : this(toolkit, { prompt -> model.get().generateContent(prompt) })

    suspend fun ask(prompt: String, feature: Feature): String =
        toolkit.call(feature) { generate(prompt) }.text.orEmpty()
}
