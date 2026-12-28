package com.vysio.data.repository

import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.vysio.data.ai.GeminiNotesAnswerer
import com.vysio.data.ai.parseAnswer
import com.vysio.data.model.AnswerError
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.Feature
import com.vysio.data.model.OverBudget
import kotlinx.coroutines.CancellationException
import org.json.JSONException
import java.io.IOException
import javax.inject.Inject

class AnswerRepositoryImpl @Inject constructor(
    private val answerer: GeminiNotesAnswerer,
) : AnswerRepository {

    override suspend fun answer(prompt: String, feature: Feature): AnswerReply = try {
        AnswerReply.Answered(parseAnswer(answerer.ask(prompt, feature)))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AnswerReply.Failed(e.toAnswerError())
    }
}

/** Firebase wraps a lost connection in its own exceptions, so look at the cause too. */
internal fun Throwable.toAnswerError(): AnswerError = when {
    this is OverBudget -> AnswerError.BUDGET
    this is JSONException -> AnswerError.GARBLED
    this is QuotaExceededException -> AnswerError.QUOTA
    this is PromptBlockedException || this is ResponseStoppedException -> AnswerError.BLOCKED
    this is IOException || this is RequestTimeoutException || cause is IOException -> AnswerError.OFFLINE
    this is FirebaseAIException -> AnswerError.SERVICE
    else -> AnswerError.OFFLINE
}
