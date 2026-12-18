package com.vysio.ask

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vysio.data.ai.GeminiNotesAnswerer
import com.vysio.data.ai.notesAnswerInstruction
import com.vysio.data.ai.notesAnswerRules
import com.vysio.data.embedding.ModelFileEmbedderProvider
import com.vysio.data.local.IndexDb
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Note
import com.vysio.data.repository.AnswerRepositoryImpl
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.data.repository.NoteIndexRepositoryImpl
import com.vysio.data.repository.NoteRepository
import com.vysio.di.AiModule
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.SearchMode
import com.vysio.domain.usecase.AskNotesUseCase
import com.vysio.domain.usecase.MIN_SCORE
import com.vysio.domain.usecase.SearchNotesUseCase
import com.vysio.search.sampleNotes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Day 18's experiment with the real model and real Gemini: five questions the notes answer, five tempting
 * ones they don't, and a general one. Then twice more: without the "use only the sources" rule, and with
 * MIN_SCORE 0. Each line says which safety net caught the question. Own in-memory index: the app's data is untouched.
 *
 * Run: ./gradlew connectedDebugAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true \
 *        -Pandroid.testInstrumentationRunnerArguments.class=com.vysio.ask.AskNotesExperiment
 * Read: adb logcat -s AskNotes
 */
@RunWith(AndroidJUnit4::class)
class AskNotesExperiment {

    private val answerable = listOf(
        "How much is the electricity bill?",
        "What time is the wedding ceremony?",
        "Which seat do I have on the flight?",
        "What do I need to carry for the passport appointment?",
        "When is the next car service due?",
    )
    private val tempting = listOf(
        "What is my Wi-Fi password?",
        "When does my passport expire?",
        "What is the dentist's phone number?",
        "How much did the wedding hall cost?",
        "What is my gym locker number?",
    )
    private val general = "What is the capital of France?"

    private class ListNotes(private val all: List<Note>) : NoteRepository {
        override fun observeAll(): Flow<List<Note>> = flowOf(all)
        override suspend fun getAll() = all
        override suspend fun getById(id: Long) = all.firstOrNull { it.id == id }
        override suspend fun insert(note: Note) = error("read only")
    }

    /** Which net caught it, or what got through. */
    private fun NotesAnswer.verdict(): String = when (this) {
        is NotesAnswer.Grounded -> "ANSWERED \"$text\" ${citations.map { "[${it.source.number}] \"${it.quote}\"" }}"
        is NotesAnswer.NotInNotes -> when (why) {
            "No note is close to this question." -> "net 1, MIN_SCORE: nothing sent"
            "Your notes don't answer this." -> "net 2, the prompt: found = false"
            else -> "net 3, the quote check: $why"
        }
        is NotesAnswer.Failed -> "FAILED $reason"
    }

    @Test fun whichNetCatchesWhat() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val embeddings = EmbeddingRepositoryImpl(ModelFileEmbedderProvider(context))
        assumeTrue("No .litertlm model on the phone", embeddings.hasModel())
        val db = Room.inMemoryDatabaseBuilder(context, IndexDb::class.java).build()
        val notes = ListNotes(sampleNotes)
        val index = NoteIndexRepositoryImpl(notes, db.chunks(), embeddings)
        check(index.catchUp() is EmbeddingOutcome.Done) { "indexing failed" }
        val search = SearchNotesUseCase(index, embeddings, notes)

        fun asker(rules: List<String>) =
            AskNotesUseCase(search, AnswerRepositoryImpl(GeminiNotesAnswerer { AiModule.buildNotesAnswerModel(notesAnswerInstruction(rules)) }))
        val full = asker(notesAnswerRules)
        val noOnlySources = asker(notesAnswerRules.drop(1)) // the first rule: "Use only the SOURCES…"

        val log = mutableListOf<String>()
        try { // one raw call first: if Gemini can't be reached, say why
            GeminiNotesAnswerer { AiModule.buildNotesAnswerModel(notesAnswerInstruction()) }.ask("SOURCES\n\nQUESTION\nping")
        } catch (e: Exception) {
            Log.e("AskNotes", "Gemini call failed", e)
        }
        log += "Scores: the best piece for each question (meaning · words)"
        for (q in answerable + tempting + general) {
            val top = (search.hits(q, SearchMode.BOTH) as EmbeddingOutcome.Done).value
            val best = top.maxByOrNull { it.cosine }
            log += "  %.2f · %d  %s  -> %s".format(best?.cosine ?: 0f, best?.words ?: 0, q,
                sampleNotes.first { it.id == best?.noteId }.title)
        }
        log += "A) Full prompt, MIN_SCORE $MIN_SCORE"
        for (q in answerable + tempting + general) log += "  $q  =>  ${full(q).verdict()}"
        log += "B) Without \"Use only the SOURCES\""
        for (q in tempting + general) log += "  $q  =>  ${noOnlySources(q).verdict()}"
        log += "C) Full prompt, MIN_SCORE 0"
        for (q in tempting + general) log += "  $q  =>  ${full(q, minScore = 0f).verdict()}"
        log += "D) Without \"Use only the SOURCES\", MIN_SCORE 0: the prompt is the only net left"
        for (q in tempting + general) log += "  $q  =>  ${noOnlySources(q, minScore = 0f).verdict()}"
        log.forEach { Log.i("AskNotes", it) }
        db.close()
    }
}
