package com.vysio.domain.usecase

import com.vysio.data.exam.examNotes
import com.vysio.data.model.AnswerError
import com.vysio.data.model.JudgeReply
import com.vysio.data.model.Verdict
import com.vysio.domain.model.Final
import com.vysio.domain.model.Graded
import com.vysio.domain.model.Judge
import com.vysio.domain.model.TwoGrades
import com.vysio.domain.model.examCases
import com.vysio.domain.model.traps
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JudgingTest {
    private fun verdict(passed: Boolean) = JudgeReply.Judged(Verdict("why", passed, true, true))
    private val passesEverything: Judge = { _, _ -> verdict(true) }
    private val perfect: Judge = { q, a -> verdict(traps.first { it.question == q && it.answer == a }.shouldPass) }

    @Test fun thePromptHasEveryNoteThenTheAnswerLast() {
        val p = judgePrompt(examNotes, "Q?", "A.")
        assertTrue(p.startsWith("NOTES\n- Electricity bill (2026-12-18): BESCOM"))
        assertTrue("- Groceries (no date): Buy milk" in p)
        assertTrue(p.endsWith("QUESTION\nQ?\n\nANSWER\nA."))
    }

    @Test fun aJudgeThatPassesEverythingCatchesOnlyTwo() = runTest {
        val r = testTheJudge(passesEverything, pauseMs = 0)
        assertEquals(listOf("a good answer", "a short answer is fine"), r.filter { it.caught }.map { it.trap.tests })
    }

    @Test fun aPerfectJudgeCatchesAllSevenInOrder() = runTest {
        val progress = mutableListOf<Int>()
        val r = testTheJudge(perfect, pauseMs = 0) { progress += it }
        assertTrue(r.all { it.caught })
        assertEquals((1..7).toList(), progress)
    }

    @Test fun anErrorIsNeverCaught() = runTest {
        val r = testTheJudge({ _, _ -> JudgeReply.Failed(AnswerError.QUOTA) }, pauseMs = 0)
        assertTrue(r.none { it.caught })
        assertEquals("Error: QUOTA", r.first().error)
    }

    @Test fun agreementListsBothWays() {
        val a = agreement(
            listOf(TwoGrades("a", true, true), TwoGrades("b", false, true), TwoGrades("c", true, false), TwoGrades("d", false, false)),
        )
        assertEquals(4, a.total)
        assertEquals(2, a.same)
        assertEquals(50, a.percent)
        assertEquals(listOf("b"), a.judgeKinder)
        assertEquals(listOf("c"), a.judgeHarsher)
        assertEquals(0, agreement(emptyList()).percent)
    }

    private fun graded(i: Int, passed: Boolean, answered: Boolean) = Graded(examCases[i], passed, "", "reply $i", 0, answered)

    @Test fun onlyAnswersTheWordsPassedAreJudged() = runTest {
        val asked = mutableListOf<String>()
        val results = listOf(graded(0, true, true), graded(1, false, true), graded(10, true, false), graded(2, true, true))
        val progress = mutableListOf<Int>()
        val finals = judgeExam(results, { q, _ -> asked += q; verdict(q != examCases[2].question) }, pauseMs = 0) { progress += it }
        assertEquals(listOf(examCases[0].question, examCases[2].question), asked)
        assertEquals(listOf(1, 2), progress)
        assertEquals(listOf(true, false, true, false), finals.map { it.passed })
        assertEquals(listOf(true, false, false, true), finals.map { it.judged })
        val lines = judgeLines(finals)
        assertEquals("Word checks only: 3/4", lines[0])
        assertEquals("Word checks + judge: 2/4", lines[1])
        assertEquals("CAUGHT ${examCases[2].question}: why", lines[2])
    }

    @Test fun aJudgeErrorFailsTheAnswer() {
        val f = Final(graded(0, true, true), null, "Error: OFFLINE")
        assertFalse(f.passed)
        assertTrue(f.judged)
        assertEquals("CAUGHT ${examCases[0].question}: Error: OFFLINE", judgeLines(listOf(f))[2])
    }
}
