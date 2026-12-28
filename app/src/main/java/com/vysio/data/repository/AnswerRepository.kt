package com.vysio.data.repository

import com.vysio.data.model.AnswerReply
import com.vysio.data.model.Feature

/** Asks Gemini to answer from the sources in [prompt]. The call is metered under [feature]. */
interface AnswerRepository {
    suspend fun answer(prompt: String, feature: Feature = Feature.ASK_NOTES): AnswerReply
}
