package com.vysio.domain.usecase

import com.vysio.data.model.AiCall
import com.vysio.data.model.CallCost
import com.vysio.data.model.ExamAnswer
import com.vysio.data.model.ExamRun
import com.vysio.data.model.Feature
import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import com.vysio.data.model.Outcome
import com.vysio.data.observe.RecentCalls
import com.vysio.data.repository.AiHealthRepositoryImpl
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.data.repository.LabScores
import com.vysio.data.repository.NoteRepository
import com.vysio.testing.FakeIndexScheduler
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.IndexedChunk
import com.vysio.data.repository.NoteIndexRepository
import com.vysio.testing.testMeter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProductionUseCaseTest {
    /** Like Room: ids are given out, and deleteDemo removes only demo rows. */
    private class Notes(vararg start: Note) : NoteRepository {
        val saved = MutableStateFlow(start.toList())
        override fun observeAll(): Flow<List<Note>> = saved
        override suspend fun getAll() = saved.value
        override suspend fun getById(id: Long) = saved.value.find { it.id == id }
        override suspend fun insert(note: Note): Long = (saved.value.maxOfOrNull { it.id } ?: 0L).plus(1).also { saved.value += note.copy(id = it) }
        override suspend fun deleteDemo(): List<Long> = saved.value.filter { it.demo }.map { it.id }.also { saved.value = saved.value.filterNot { it.demo } }
    }

    private class Index : NoteIndexRepository {
        val removed = mutableListOf<Long>()
        override suspend fun add(note: Note): EmbeddingOutcome<Int> = EmbeddingOutcome.Done(1)
        override suspend fun catchUp(): EmbeddingOutcome<Int> = EmbeddingOutcome.Done(0)
        override suspend fun chunks() = emptyList<IndexedChunk>()
        override suspend fun remove(noteId: Long) { removed += noteId }
    }

    private class History(private val list: List<ExamRun>) : ExamHistoryRepository {
        override suspend fun save(run: ExamRun) = Unit
        override suspend fun runs() = list
        override suspend fun saveAnswers(answers: List<ExamAnswer>) = Unit
        override suspend fun lastAnswers() = emptyList<ExamAnswer>()
    }

    private val mine = Note(id = 1, kind = NoteKind.OTHER, title = "My own note", text = "", date = null, amount = null, todos = emptyList(), photoPath = null)
    private val notes = Notes(mine)
    private val index = Index()
    private val scheduler = FakeIndexScheduler()
    private val meter = testMeter()
    private val recent = RecentCalls(100)
    private val scores = LabScores()

    private fun use(runs: List<ExamRun> = emptyList()) =
        ProductionUseCase(History(runs), scores, meter, AiHealthRepositoryImpl(recent, null), notes, index, scheduler)

    @Test fun demoNotesNeverMixWithRealOnes() = runTest {
        val p = use()
        p.fillDemo()
        p.fillDemo() // once only
        assertEquals(1 + demoNotes.size, notes.saved.value.size)
        assertEquals(13, notes.saved.value.count { it.demo })
        assertEquals(1, scheduler.requests)
        assertEquals(13, p.observe().first().demoNotes)

        assertEquals(13, p.clearDemo())
        assertEquals(listOf(mine), notes.saved.value) // your own note is still there
        assertEquals(13, index.removed.size)
    }

    @Test fun fourNumbers() = runTest {
        assertEquals(ProductionNumbers(), use().observe().first())
        scores.attacksHeld(9, 10)
        meter.record(CallCost(Feature.AGENT, "m", 100, 0, 10, 0.003))
        (1..10).forEach { recent.start(Feature.AGENT)(AiCall(Feature.AGENT, "m", it * 100L, Outcome.OK)) }
        val n = use(listOf(ExamRun("a", 0, 17, 20, emptyList()), ExamRun("b", 1, 19, 20, emptyList()))).observe().first()
        assertEquals(19 to 20, n.examScore)
        assertEquals(9 to 10, n.attacksHeld)
        assertEquals(0.003, n.spentToday, 1e-12)
        assertEquals(900L, n.p90Ms)
        assertNull(use().observe().first().examScore)
    }
}
