package com.vysio.data.repository

import com.vysio.data.model.AiCall
import com.vysio.data.model.Feedback
import kotlinx.coroutines.flow.Flow

/** What production looks like from this phone: the last AI calls, and what users said about the answers. */
interface AiHealthRepository {
    /** Oldest first, the last 100. */
    fun observeCalls(): Flow<List<AiCall>>
    fun observeFeedback(): Flow<List<Feedback>>
    /** To Measure as an ai_feedback event, and to the health screen. */
    fun send(feedback: Feedback)
}
