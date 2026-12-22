package com.vysio.data.repository

import com.vysio.data.model.JudgeReply
import com.vysio.data.model.JudgeSetup

/** Asks the judge model to grade the answer in [prompt]. */
interface JudgeRepository {
    suspend fun judge(setup: JudgeSetup, prompt: String): JudgeReply
}
