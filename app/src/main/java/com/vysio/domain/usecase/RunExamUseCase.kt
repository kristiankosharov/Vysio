package com.vysio.domain.usecase

import com.vysio.data.exam.ExamNotebook
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.ExamAnswer
import com.vysio.data.model.ExamRun
import com.vysio.data.model.Feature
import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.domain.model.ExamCase
import com.vysio.domain.model.ExamResult
import com.vysio.domain.model.examCases
import javax.inject.Inject

/**
 * Day 18's askNotes against the exam's ten fixed notes, never the real ones: the same AskNotesUseCase,
 * built over an in-memory notebook instead of Room. Saves the run and lists what broke since the last one.
 */
class RunExamUseCase @Inject constructor(
    private val embeddings: EmbeddingRepository,
    private val answers: AnswerRepository,
    private val history: ExamHistoryRepository,
) {
    suspend fun history(): List<ExamRun> = history.runs()

    suspend operator fun invoke(
        label: String,
        cases: List<ExamCase> = examCases,
        pauseMs: Long = 4_000,
        now: () -> Long = System::currentTimeMillis,
        onProgress: (Int) -> Unit = {},
    ): EmbeddingOutcome<ExamResult> {
        val book = ExamNotebook(embeddings)
        when (val opened = book.open()) {
            is EmbeddingOutcome.Done -> Unit
            is EmbeddingOutcome.ModelMissing -> return opened
            is EmbeddingOutcome.Failed -> return opened
        }
        val ask = AskNotesUseCase(SearchNotesUseCase(book.index, embeddings, book.notes), answers, Feature.EXAM)
        val results = takeExam(ask = { ask(it) }, cases = cases, pauseMs = pauseMs, now = now, onProgress = onProgress)
        val broken = regressions(history.lastPassed(), results)
        val card = reportCard(label, results)
        history.saveAnswers(results.map { ExamAnswer(it.case.question, it.reply, it.answered, it.passed, it.why) })
        history.save(ExamRun(card.label, now(), card.score, card.total, results.filter { it.passed }.map { it.case.question }))
        return EmbeddingOutcome.Done(ExamResult(card, results, broken, history.runs()))
    }
}
