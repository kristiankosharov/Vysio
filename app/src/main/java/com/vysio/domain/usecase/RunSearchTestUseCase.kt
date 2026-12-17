package com.vysio.domain.usecase

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.repository.NoteRepository
import com.vysio.data.repository.ProbeRepository
import com.vysio.domain.model.ModeReport
import com.vysio.domain.model.ProbeCheck
import com.vysio.domain.model.SearchMode
import com.vysio.domain.model.SearchTestReport
import javax.inject.Inject

/**
 * Asks every test question with all three searches. Recall@5: how many questions had the right
 * note in the top 5. Also times one search, since meaning costs a model call and words don't.
 */
class RunSearchTestUseCase internal constructor(
    private val search: SearchNotesUseCase,
    private val probes: ProbeRepository,
    private val notes: NoteRepository,
    private val nanoTime: () -> Long,
) {
    @Inject constructor(search: SearchNotesUseCase, probes: ProbeRepository, notes: NoteRepository) :
        this(search, probes, notes, System::nanoTime)

    suspend operator fun invoke(): EmbeddingOutcome<SearchTestReport> {
        val questions = probes.getAll()
        if (questions.isEmpty()) return EmbeddingOutcome.Done(SearchTestReport(emptyList(), emptyList()))
        val titles = notes.getAll().associate { it.id to it.title }

        val found = HashMap<SearchMode, List<List<Long>>>() // per mode, per question: the top note ids
        val reports = SearchMode.entries.map { mode ->
            val start = nanoTime()
            found[mode] = questions.map { probe ->
                when (val hits = search.hits(probe.question, mode, k = 5)) {
                    is EmbeddingOutcome.Done -> hits.value.map { it.noteId }
                    is EmbeddingOutcome.ModelMissing -> return hits
                    is EmbeddingOutcome.Failed -> return hits
                }
            }
            val ms = (nanoTime() - start) / 1_000_000f / questions.size
            val recall = questions.indices.count { i -> questions[i].noteId in found.getValue(mode)[i] }.toFloat() / questions.size
            ModeReport(mode, recall, ms)
        }

        val checks = questions.mapIndexed { i, probe ->
            ProbeCheck(
                probe = probe,
                expectedTitle = titles[probe.noteId],
                found = SearchMode.entries.associateWith { probe.noteId in found.getValue(it)[i] },
                top = SearchMode.entries.associateWith { mode -> found.getValue(mode)[i].map { titles[it] ?: "?" } },
            )
        }
        return EmbeddingOutcome.Done(SearchTestReport(reports, checks))
    }
}
