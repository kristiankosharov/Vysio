package com.vysio.domain.usecase

import com.vysio.data.exam.examNotes
import com.vysio.data.model.JudgeSetup
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.data.repository.JudgeRepository
import com.vysio.domain.model.Final
import com.vysio.domain.model.Graded
import com.vysio.domain.model.Judge
import com.vysio.domain.model.TrapResult
import com.vysio.domain.model.examCases
import javax.inject.Inject

/** A second model grades the exam's answers, after it has proved itself on the traps. */
class JudgeExamUseCase @Inject constructor(
    private val judges: JudgeRepository,
    private val history: ExamHistoryRepository,
) {
    fun judge(setup: JudgeSetup): Judge = { question, answer -> judges.judge(setup, judgePrompt(examNotes, question, answer)) }

    suspend fun testTraps(setup: JudgeSetup, pauseMs: Long = 4_000, onProgress: (Int) -> Unit = {}): List<TrapResult> =
        testTheJudge(judge(setup), pauseMs = pauseMs, onProgress = onProgress)

    /** The last exam run's answers, as the exam graded them. Empty before the first run. */
    suspend fun lastRun(): List<Graded> {
        val cases = examCases.associateBy { it.question }
        return history.lastAnswers().mapNotNull { a ->
            cases[a.question]?.let { Graded(it, a.passed, a.why, a.reply, ms = 0, answered = a.answered) }
        }
    }

    suspend fun judgeRun(setup: JudgeSetup, results: List<Graded>, pauseMs: Long = 4_000, onProgress: (Int) -> Unit = {}): List<Final> =
        judgeExam(results, judge(setup), pauseMs, onProgress)
}
