package com.vysio.domain.usecase

import com.vysio.data.model.ExamAnswer
import com.vysio.data.model.ExamRun
import com.vysio.data.model.JudgeReply
import com.vysio.data.model.JudgeSetup
import com.vysio.data.model.Verdict
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.data.repository.JudgeRepository
import com.vysio.domain.model.examCases
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JudgeExamUseCaseTest {
    private val prompts = mutableListOf<Pair<JudgeSetup, String>>()
    private val judges = object : JudgeRepository {
        override suspend fun judge(setup: JudgeSetup, prompt: String): JudgeReply {
            prompts += setup to prompt
            return JudgeReply.Judged(Verdict("ok", true, true, true))
        }
    }
    private val history = object : ExamHistoryRepository {
        var answers = emptyList<ExamAnswer>()
        override suspend fun save(run: ExamRun) = Unit
        override suspend fun runs() = emptyList<ExamRun>()
        override suspend fun saveAnswers(answers: List<ExamAnswer>) { this.answers = answers }
        override suspend fun lastAnswers() = answers
    }
    private val useCase = JudgeExamUseCase(judges, history)

    @Test fun theLastRunComesBackAsGraded() = runTest {
        history.answers = listOf(
            ExamAnswer(examCases[0].question, "Rs 1840", answered = true, passed = true, why = "Pass"),
            ExamAnswer("a question no longer in the exam", "x", true, true, "Pass"),
        )
        val run = useCase.lastRun()
        assertEquals(1, run.size)
        assertEquals(examCases[0], run.single().case)
        assertEquals("Rs 1840", run.single().reply)
        assertTrue(run.single().answered)
    }

    @Test fun theJudgeSeesTheExamNotesAndTheSetup() = runTest {
        val setup = JudgeSetup(dropInstructionsRule = true)
        val traps = useCase.testTraps(setup, pauseMs = 0)
        assertEquals(7, traps.size)
        assertTrue(prompts.all { it.first == setup && "BESCOM" in it.second })
        history.answers = listOf(ExamAnswer(examCases[0].question, "Rs 1840", true, true, "Pass"))
        val finals = useCase.judgeRun(setup, useCase.lastRun(), pauseMs = 0)
        assertTrue(finals.single().passed)
    }
}
