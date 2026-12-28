package com.vysio.domain.usecase

import com.vysio.domain.model.examCases
import com.vysio.data.model.AnswerError
import com.vysio.data.model.Feature
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.ModelAnswer
import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.ExamHistoryRepositoryImpl
import com.vysio.domain.model.ExamKind
import com.vysio.domain.model.ExamResult
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RunExamUseCaseTest {
    @get:Rule val folder = TemporaryFolder()

    private var reply: AnswerReply = AnswerReply.Answered(ModelAnswer(false, "", emptyList()))
    private val prompts = mutableListOf<String>()
    private val answers = object : AnswerRepository {
        override suspend fun answer(prompt: String, feature: Feature): AnswerReply { prompts += prompt; return reply }
    }
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private val history by lazy { ExamHistoryRepositoryImpl(File(folder.root, "h.jsonl"), Dispatchers.Unconfined) }
    private val runExam by lazy { RunExamUseCase(EmbeddingRepositoryImpl(provider), answers, history) }

    private suspend fun run(label: String) = (runExam(label, pauseMs = 0, now = { 7L }) as EmbeddingOutcome.Done<ExamResult>).value

    @Test fun refusingEverythingPassesOnlyTheRefusals() = runTest {
        val result = run("baseline")
        assertEquals(6, result.card.score)
        assertEquals("6/6", result.card.byKind[ExamKind.NOT_IN_NOTES])
        assertTrue(result.regressions.isEmpty())
        assertEquals(listOf("baseline"), result.history.map { it.label })
        assertEquals(7L, result.history.single().time)
        assertTrue(prompts.any { "BESCOM" in it }) // Gemini read the exam's notes, not the real ones
        val saved = history.lastAnswers()
        assertEquals(examCases.size, saved.size)
        assertEquals(result.results.map { it.passed }, saved.map { it.passed })
    }

    @Test fun aBrokenNetworkFailsEverythingAndShowsWhatBroke() = runTest {
        run("baseline")
        reply = AnswerReply.Failed(AnswerError.OFFLINE)
        embedder.failWith = null
        val second = run("offline")
        // Refusals that never reach Gemini (nothing close enough) still pass; the rest error out.
        assertTrue(second.card.score <= 6)
        assertTrue(second.card.failed.any { it.why.startsWith("Error:") })
        assertEquals(second.card.failed.filter { it.case.kind == ExamKind.NOT_IN_NOTES }.map { it.case.question }, second.regressions.map { it.case.question })
        assertEquals(listOf("baseline", "offline"), runExam.history().map { it.label })
    }

    @Test fun noModelNoRun() = runTest {
        provider.embedder = null
        assertTrue(runExam("x", pauseMs = 0) is EmbeddingOutcome.ModelMissing)
        assertTrue(history.runs().isEmpty())
    }

    @Test fun aFailingModelStopsTheRun() = runTest {
        embedder.failWith = IllegalStateException("broken")
        assertTrue(runExam("x", pauseMs = 0) is EmbeddingOutcome.Failed)
    }
}
