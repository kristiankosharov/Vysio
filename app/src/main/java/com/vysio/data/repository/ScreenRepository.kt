package com.vysio.data.repository

import com.vysio.data.model.ScreenReply

/** Asks Gemini to design one screen from the notes in [prompt]. Observed and budgeted as "This week". */
interface ScreenRepository {
    suspend fun design(prompt: String): ScreenReply
}
