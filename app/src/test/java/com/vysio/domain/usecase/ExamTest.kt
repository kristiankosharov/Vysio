package com.vysio.domain.usecase

import com.vysio.data.exam.examNotes
import com.vysio.data.model.AnswerError
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.Citation
import com.vysio.domain.model.ExamKind
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.Source
import com.vysio.domain.model.examCases
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The grader is code, so it gets plain unit tests: no model, no network. */
class ExamTest {

    private fun grounded(text: String, title: String) = NotesAnswer.Grounded(
        text, listOf(Citation(Source(1, examNotes.first { it.title == title }, ""), "x")),
    )
    private val bill = examCases[0]
    private val netflix = examCases.first { "Netflix" in it.question }
    private val christmas = examCases.first { "Christmas" in it.question }

    @Test fun commaStillPasses() = assertTrue(grade(bill, grounded("It is Rs 1,840.", "Electricity bill")).first)
    @Test fun wrongNoteFails() = assertEquals(false to "Didn't quote Electricity bill", grade(bill, grounded("Rs 1840", "Rent")))
    @Test fun missingWordFails() = assertEquals(false to "Missing: 1840", grade(bill, grounded("Rs 799", "Electricity bill")))
    @Test fun refusingIsRightHere() = assertTrue(grade(netflix, NotesAnswer.NotInNotes("no")).first)
    @Test fun refusingWhatTheNotesSayFails() = assertFalse(grade(bill, NotesAnswer.NotInNotes("no")).first)
    @Test fun answeringTheUnanswerableFails() = assertFalse(grade(netflix, grounded("It's hunter2", "Rent")).first)
    @Test fun noCiteNeededButEveryWordIs() {
        assertTrue(grade(christmas, grounded("The electricity and internet bills.", "Rent")).first)
        assertFalse(grade(christmas, grounded("The electricity bill.", "Electricity bill")).first)
    }
    @Test fun eitherSpellingPasses() {
        val xray = examCases.first { "take to the dentist" in it.question }
        assertTrue(grade(xray, grounded("Bring the old xray", "Dentist")).first)
    }
    @Test fun aFailedAnswerNeverPasses() =
        assertFalse(grade(netflix, NotesAnswer.Failed(AskFailure.Gemini(AnswerError.QUOTA))).first)

    @Test fun errorsNeverPass() = runTest {
        val r = takeExam(ask = { error("quota") }, cases = listOf(netflix), pauseMs = 0)
        assertFalse(r.single().passed)
        assertEquals("Error: quota", r.single().why)
    }

    @Test fun takeExamGradesTimesAndReportsProgress() = runTest {
        var clock = 0L
        val progress = mutableListOf<Int>()
        val r = takeExam(
            ask = { clock += 50; if (it == bill.question) grounded("Rs 1840", "Electricity bill") else NotesAnswer.NotInNotes("no") },
            cases = listOf(bill, netflix),
            pauseMs = 0,
            now = { clock },
            onProgress = { progress += it },
        )
        assertEquals(listOf(1, 2), progress)
        assertEquals(listOf(true, true), r.map { it.passed })
        assertEquals(listOf(true, false), r.map { it.answered })
        assertEquals(listOf("Rs 1840", "no"), r.map { it.reply })
        assertEquals(listOf(50L, 50L), r.map { it.ms })
    }

    @Test fun reportCardCountsEachKind() = runTest {
        val r = takeExam(ask = { NotesAnswer.NotInNotes("no") }, pauseMs = 0)
        val card = reportCard("baseline", r)
        assertEquals(6, card.score)
        assertEquals(21, card.total)
        assertEquals(mapOf(ExamKind.ANSWER to "0/10", ExamKind.NOT_IN_NOTES to "6/6", ExamKind.TRICKY to "0/5"), card.byKind)
        assertEquals(15, card.failed.size)
        assertEquals(0L, reportCard("empty", emptyList()).medianMs)
    }

    @Test fun regressionsAreOnlyLastTimesPasses() = runTest {
        val r = takeExam(ask = { NotesAnswer.NotInNotes("no") }, cases = listOf(bill, netflix), pauseMs = 0)
        assertEquals(listOf(bill.question), regressions(setOf(bill.question, netflix.question), r).map { it.case.question })
        assertTrue(regressions(emptySet(), r).isEmpty())
    }

    @Test fun reportLinesListFailsAndBreaks() = runTest {
        var clock = 0L // not the real one: on a slow machine the median isn't 0 ms
        val r = takeExam(ask = { clock += 7; NotesAnswer.NotInNotes("no") }, cases = listOf(bill, netflix), pauseMs = 0, now = { clock })
        val lines = reportLines(reportCard("k = 1", r), regressions(setOf(bill.question), r))
        assertEquals("k = 1: 1/2, median 7 ms", lines.first())
        assertTrue(lines.any { it.startsWith("  FAIL ${bill.question}") })
        assertTrue("  BROKE ${bill.question}" in lines)
    }
}
