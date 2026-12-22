package com.vysio.data.repository

import com.vysio.data.model.ExamAnswer
import com.vysio.data.model.ExamRun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ExamHistoryRepositoryImplTest {
    @get:Rule val folder = TemporaryFolder()
    private val file by lazy { File(folder.root, "exam-history.jsonl") }
    private val history by lazy { ExamHistoryRepositoryImpl(file, Dispatchers.Unconfined) }

    @Test fun emptyBeforeTheFirstRun() = runTest {
        assertTrue(history.runs().isEmpty())
        assertTrue(history.lastPassed().isEmpty())
    }

    @Test fun oneLinePerRunAndTheLastOneCounts() = runTest {
        val first = ExamRun("baseline", 1, 17, 20, listOf("a", "b"))
        val second = ExamRun("k = 1, \"quoted\"", 2, 15, 20, listOf("a"))
        history.save(first)
        history.save(second)
        assertEquals(2, file.readLines().size)
        assertEquals(listOf(first, second), history.runs())
        assertEquals(setOf("a"), history.lastPassed())
    }

    @Test fun aBrokenLineIsSkipped() = runTest {
        file.writeText("not json\n\n")
        history.save(ExamRun("ok", 3, 1, 1, emptyList()))
        assertEquals(listOf("ok"), history.runs().map { it.label })
    }

    @Test fun theLastAnswersReplaceTheOnesBefore() = runTest {
        assertTrue(history.lastAnswers().isEmpty())
        history.saveAnswers(listOf(ExamAnswer("q1", "old", true, true, "Pass")))
        val now = listOf(ExamAnswer("q1", "Rs 1,840\nsecond line", true, false, "Missing: x"), ExamAnswer("q2", "", false, true, "Said it's not"))
        history.saveAnswers(now)
        assertEquals(now, history.lastAnswers())
    }
}
