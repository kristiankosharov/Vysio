package com.vysio.data.repository

import com.vysio.data.model.AnswerReply

/** Asks Gemini to answer from the sources in [prompt]. */
interface AnswerRepository {
    suspend fun answer(prompt: String): AnswerReply
}
