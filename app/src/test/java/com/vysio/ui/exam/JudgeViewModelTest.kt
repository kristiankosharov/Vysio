package com.vysio.ui.exam

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.ai.ANSWER_MODEL
import com.vysio.data.model.AnswerError
import com.vysio.data.model.ExamAnswer
import com.vysio.data.model.ExamRun
import com.vysio.data.model.JudgeReply
import com.vysio.data.model.JudgeSetup
import com.vysio.data.model.Verdict
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.data.repository.JudgeRepository
import com.vysio.domain.model.examCases
import com.vysio.domain.model.traps
import com.vysio.domain.usecase.JudgeExamUseCase
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JudgeViewModelTest {

    private val history = object : ExamHistoryRepository {
        var answers = emptyList<ExamAnswer>()
        override suspend fun save(run: ExamRun) = Unit
        override suspend fun runs() = emptyList<ExamRun>()
        override suspend fun saveAnswers(answers: List<ExamAnswer>) { this.answers = answers }
        override suspend fun lastAnswers() = answers
    }

    /** A perfect judge on the traps; on the exam it fails anything that says "wrong". */
    private var fail: AnswerError? = null
    private var gate: CompletableDeferred<Unit>? = null
    private val setups = mutableListOf<JudgeSetup>()
    private val judges = object : JudgeRepository {
        override suspend fun judge(setup: JudgeSetup, prompt: String): JudgeReply {
            gate?.await()
            setups += setup
            fail?.let { return JudgeReply.Failed(it) }
            val answer = prompt.substringAfter("ANSWER\n")
            val trap = traps.firstOrNull { it.answer == answer }
            val passed = trap?.shouldPass ?: ("wrong" !in answer)
            return JudgeReply.Judged(Verdict("because", passed, true, true))
        }
    }

    // 12 answered (two with "wrong"), then the 6 refusals, then 2 failed answers.
    private val run = examCases.mapIndexed { i, c ->
        when {
            i < 10 -> ExamAnswer(c.question, if (i < 2) "wrong $i" else "right $i", answered = true, passed = true, why = "Pass")
            i < 16 -> ExamAnswer(c.question, "Your notes don't answer this.", answered = false, passed = true, why = "Said it's not in the notes")
            i < 18 -> ExamAnswer(c.question, "right $i", answered = true, passed = true, why = "Pass")
            else -> ExamAnswer(c.question, "Rs 1", answered = true, passed = false, why = "Missing: 1840")
        }
    }

    private fun TransformTestScope.newViewModel() =
        JudgeViewModel(JudgeExamUseCase(judges, history), pauseMs = 0, stateDispatcher = testDispatcher, scope = backgroundScope)

    private fun TransformTestScope.settle() {
        advanceUntilIdle()
        advance()
    }

    @Test fun beforeAnyRunThereIsNothingToGrade() = transformTest {
        val vm = newViewModel()
        settle()
        assertEquals(0, vm.state.value.lastRunSize)
        assertTrue(vm.state.value.toGrade.isEmpty())
        assertFalse(vm.state.value.allGraded)
        vm.compare()
        settle()
        assertNull(vm.state.value.judgeGrades)
    }

    @Test fun trapsDecideWhetherTheJudgeIsTrusted() = transformTest {
        history.answers = run
        val vm = newViewModel()
        settle()
        vm.judgeRun() // not trusted yet: nothing happens
        settle()
        assertNull(vm.state.value.finals)

        vm.testJudge()
        settle()
        assertEquals(7, vm.state.value.traps!!.count { it.caught })
        assertTrue(vm.state.value.trusted)

        fail = AnswerError.QUOTA
        vm.change(JudgeSetup(model = ANSWER_MODEL)) // a new judge proves itself again
        settle()
        assertNull(vm.state.value.traps)
        vm.testJudge()
        settle()
        assertFalse(vm.state.value.trusted)
        assertEquals(ANSWER_MODEL, setups.last().model)
    }

    @Test fun yourGradesThenTheJudgesThenTheAgreement() = transformTest {
        history.answers = run
        val vm = newViewModel()
        settle()
        val toGrade = vm.state.value.toGrade
        assertEquals(TO_GRADE, toGrade.size)
        assertTrue(toGrade.all { it.answered }) // real answers first
        assertEquals(examCases.size, vm.state.value.lastRunSize)

        // You fail the first "wrong" one and pass everything else, including the second "wrong" one;
        // you also fail one right answer.
        toGrade.forEachIndexed { i, g -> vm.grade(g.case.question, passed = i != 0 && i != 5) }
        settle()
        assertTrue(vm.state.value.allGraded)
        assertNull(vm.state.value.judgeGrades) // hidden until you ask

        vm.compare()
        settle()
        val a = vm.state.value.agreement!!
        assertEquals(8, a.same)
        assertEquals(listOf(toGrade[5].case.question), a.judgeKinder)
        assertEquals(listOf(toGrade[1].case.question), a.judgeHarsher)

        vm.grade(toGrade[0].case.question, true) // locked once compared
        settle()
        assertEquals(false, vm.state.value.mine[toGrade[0].case.question])
    }

    @Test fun aJudgeErrorIsNoGradeAndCanBeAskedAgain() = transformTest {
        history.answers = run
        fail = AnswerError.OFFLINE
        val vm = newViewModel()
        settle()
        vm.state.value.toGrade.forEach { vm.grade(it.case.question, true) }
        vm.compare()
        settle()
        val grades = vm.state.value.judgeGrades!!
        assertTrue(grades.values.all { it.error && it.reason == "Error: OFFLINE" })
        assertEquals(10, vm.state.value.judgeErrors)
        assertEquals(0, vm.state.value.agreement!!.total) // an error is no grade, not a fail

        fail = null
        val asked = setups.size
        vm.compare() // asks only the ones with no grade
        settle()
        assertEquals(asked + 10, setups.size)
        assertEquals(0, vm.state.value.judgeErrors)
        assertEquals(10, vm.state.value.agreement!!.total)
        vm.compare() // nothing left to ask
        settle()
        assertEquals(asked + 10, setups.size)
    }

    @Test fun theWholeRunWithBothScores() = transformTest {
        history.answers = run
        val vm = newViewModel()
        settle()
        vm.testJudge()
        settle()
        vm.judgeRun()
        settle()
        val finals = vm.state.value.finals!!
        assertEquals(18, finals.count { it.graded.passed })
        assertEquals(16, finals.count { it.passed }) // the two "wrong" answers caught
        assertNull(vm.state.value.busy)
    }

    @Test fun oneJobAtATimeAndANewRunStartsOver() = transformTest {
        history.answers = run
        gate = CompletableDeferred()
        val vm = newViewModel()
        settle()
        vm.testJudge()
        settle()
        assertEquals(JudgeTask.TRAPS, vm.state.value.busy)
        vm.change(JudgeSetup(model = ANSWER_MODEL)) // ignored while busy
        vm.judgeRun()
        gate!!.complete(Unit)
        settle()
        assertEquals(JudgeSetup(), vm.state.value.setup)
        assertNull(vm.state.value.finals)

        vm.grade(examCases[0].question, true)
        vm.change(JudgeSetup()) // same setup: nothing changes
        settle()
        assertTrue(vm.state.value.trusted)
        history.answers = run.take(3)
        vm.reload()
        settle()
        assertTrue(vm.state.value.mine.isEmpty())
        assertEquals(3, vm.state.value.toGrade.size)
        vm.reload() // the same run again keeps your grades
        settle()
        assertEquals(3, vm.state.value.lastRunSize)
    }
}
