package com.vysio.data.repository

import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.GenerateContentResponse
import com.vysio.data.ai.AiToolkit
import com.vysio.data.ai.parseScreenBlocks
import com.vysio.data.model.Feature
import com.vysio.data.model.ScreenReply
import com.vysio.di.ScreenDesignModel
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class ScreenRepositoryImpl internal constructor(
    private val toolkit: AiToolkit,
    private val generate: suspend (String) -> GenerateContentResponse,
) : ScreenRepository {
    @Inject constructor(
        @ScreenDesignModel model: dagger.Lazy<GenerativeModel>,
        toolkit: AiToolkit,
    ) : this(toolkit, { model.get().generateContent(it) })

    override suspend fun design(prompt: String): ScreenReply = try {
        val reply = toolkit.call(Feature.DESIGN_SCREEN) { generate(prompt) }
        ScreenReply.Designed(parseScreenBlocks(reply.text.orEmpty()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ScreenReply.Failed(e.toAnswerError())
    }
}
