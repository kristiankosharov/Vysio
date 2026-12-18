package com.vysio.search

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vysio.data.embedding.ModelFileEmbedderProvider
import com.vysio.data.local.IndexDb
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Note
import com.vysio.data.model.Probe
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.NoteIndexRepositoryImpl
import com.vysio.data.repository.NoteRepository
import com.vysio.data.repository.ProbeRepository
import com.vysio.domain.model.SearchMode
import com.vysio.domain.usecase.RunSearchTestUseCase
import com.vysio.domain.usecase.SearchNotesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Day 17's comparison with the real model on the phone: words, meaning and both, Recall@5 over
 * 10 questions asked the way you would really ask them. Uses its own in-memory index and notes,
 * so the app's data is untouched. Needs the .litertlm model pushed; skipped without it.
 *
 * Run: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.vysio.search.SearchRecallTest
 * Read: adb logcat -s SearchRecall
 */
@RunWith(AndroidJUnit4::class)
class SearchRecallTest {

    private val probes = listOf(
        Probe(1, "how much is the power bill", 1),
        Probe(2, "when do I see the teeth doctor", 2),
        Probe(3, "what time is the shaadi on saturday", 3),
        Probe(4, "who is working on the app crash", 4),
        Probe(5, "what food do I need to buy", 5),
        Probe(6, "mom's blood pressure tablets", 6),
        Probe(7, "when is the car due for its next check", 7),
        Probe(8, "did I pay the landlord this month", 8),
        Probe(9, "which seat do I have on the plane", 9),
        Probe(10, "school meeting about my kid's marks", 10),
    )

    private class ListNotes(private val all: List<Note>) : NoteRepository {
        override fun observeAll(): Flow<List<Note>> = flowOf(all)
        override suspend fun getAll() = all
        override suspend fun getById(id: Long) = all.firstOrNull { it.id == id }
        override suspend fun insert(note: Note) = error("read only")
    }

    private class ListProbes(private val all: List<Probe>) : ProbeRepository {
        override fun observeAll(): Flow<List<Probe>> = flowOf(all)
        override suspend fun getAll() = all
        override suspend fun add(question: String, noteId: Long) = error("read only")
        override suspend fun delete(id: Long) = error("read only")
    }

    @Test fun compareSearches() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val embeddings = EmbeddingRepositoryImpl(ModelFileEmbedderProvider(context))
        assumeTrue("No .litertlm model on the phone", embeddings.hasModel())

        val db = Room.inMemoryDatabaseBuilder(context, IndexDb::class.java).build()
        val noteRepo = ListNotes(sampleNotes)
        val index = NoteIndexRepositoryImpl(noteRepo, db.chunks(), embeddings)
        check(index.catchUp() is EmbeddingOutcome.Done) { "indexing failed" }
        val search = SearchNotesUseCase(index, embeddings, noteRepo)
        search.hits("warm up", SearchMode.MEANING) // the first call loads the model: keep it out of the timing

        val report = (RunSearchTestUseCase(search, ListProbes(probes), noteRepo)() as EmbeddingOutcome.Done).value
        val log = buildString {
            appendLine("Notes: ${sampleNotes.size}, questions: ${probes.size}")
            appendLine("Right note in the top 5:")
            report.modes.forEach { m ->
                val label = mapOf(SearchMode.WORDS to "Words only:   ", SearchMode.MEANING to "Meaning only: ", SearchMode.BOTH to "Both together:")[m.mode]
                appendLine("$label ${Math.round(m.recallAt5 * probes.size)} of ${probes.size}   (%.1f ms per search)".format(m.msPerSearch))
            }
            report.failed.forEach { c ->
                appendLine("MISSED \"${c.probe.question}\" -> ${c.expectedTitle}")
                SearchMode.entries.filter { c.found[it] == false }.forEach { appendLine("   ${it.label}: ${c.top[it].orEmpty().ifEmpty { listOf("nothing") }}") }
            }
        }
        log.lines().forEach { Log.i("SearchRecall", it) }
        db.close()
    }
}
