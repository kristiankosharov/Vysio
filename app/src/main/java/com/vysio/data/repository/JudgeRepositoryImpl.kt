package com.vysio.data.repository

import android.util.Log
import com.vysio.data.ai.JudgeCaller
import com.vysio.data.ai.judgeInstruction
import com.vysio.data.ai.parseVerdict
import com.vysio.data.model.AnswerError
import com.vysio.data.model.JudgeReply
import com.vysio.data.model.JudgeSetup
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/** A timeout or a lost connection gets one more try; a used-up quota or a garbled reply doesn't. */
class JudgeRepositoryImpl @Inject constructor(private val caller: JudgeCaller) : JudgeRepository {
    override suspend fun judge(setup: JudgeSetup, prompt: String): JudgeReply {
        val first = once(setup, prompt)
        val retry = first is JudgeReply.Failed && (first.error == AnswerError.SERVICE || first.error == AnswerError.OFFLINE)
        return if (retry) once(setup, prompt) else first
    }

    private suspend fun once(setup: JudgeSetup, prompt: String): JudgeReply = try {
        JudgeReply.Judged(parseVerdict(caller.call(setup.model, judgeInstruction(setup), prompt)))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Judge", "${setup.model} failed: ${e.javaClass.simpleName}") // the type only: a message can hold user text
        JudgeReply.Failed(e.toAnswerError())
    }
}
