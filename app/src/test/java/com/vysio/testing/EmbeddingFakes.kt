package com.vysio.testing

import com.vysio.data.embedding.Embedder
import com.vysio.data.embedding.EmbedderProvider
import com.vysio.data.index.IndexScheduler
import com.vysio.data.embedding.normalize
import com.vysio.data.model.Note
import com.vysio.data.model.Probe
import com.vysio.data.repository.NoteRepository
import com.vysio.data.repository.ProbeRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * A pretend model: each text becomes a vector from the topics it mentions, so texts sharing
 * a topic score high and texts with none in common score 0.
 */
class FakeEmbedder(private val topics: List<String> = listOf("bill", "milk", "dentist", "rent")) : Embedder {
    val seen = mutableListOf<String>()
    var failWith: Exception? = null
    var gate: CompletableDeferred<Unit>? = null // set it to hold a request open
    override val modelId = "fake:1"
    override var isReady = false

    private suspend fun vector(text: String): FloatArray {
        seen += text
        gate?.await()
        failWith?.let { throw it }
        isReady = true
        val lower = text.lowercase()
        return normalize(FloatArray(topics.size + 1) { i -> if (i == topics.size) 0.1f else if (topics[i] in lower) 1f else 0f })
    }

    override suspend fun forSimilarity(text: String) = vector(text)
    override suspend fun forQuery(text: String) = vector(text)
    override suspend fun forDocument(title: String, text: String) = vector("$title $text")
    override suspend fun close() { isReady = false }
}

class FakeEmbedderProvider(var embedder: Embedder? = FakeEmbedder()) : EmbedderProvider {
    override val modelFolder = "/sdcard/Android/data/com.vysio/files"
    override val isLoaded get() = embedder?.isReady == true
    override fun embedderOrNull() = embedder
}

class FakeNoteRepository(notes: List<Note> = emptyList()) : NoteRepository {
    val saved = MutableStateFlow(notes)
    override fun observeAll(): Flow<List<Note>> = saved
    override suspend fun getAll() = saved.value
    override suspend fun getById(id: Long) = saved.value.firstOrNull { it.id == id }
    override suspend fun insert(note: Note): Long { saved.value = listOf(note) + saved.value; return note.id }
}

fun note(id: Long, title: String, text: String = "") = Note(
    id = id, kind = com.vysio.data.model.NoteKind.OTHER, title = title, text = text,
    date = null, amount = null, todos = emptyList(), photoPath = null,
)

/** Counts the requests; [running] is what the screen sees as "Indexing your notes…". */
class FakeIndexScheduler : IndexScheduler {
    var requests = 0
    val running = MutableStateFlow(false)
    override fun indexSoon() { requests++ }
    override fun indexing(): Flow<Boolean> = running
}

class FakeProbeRepository(probes: List<Probe> = emptyList()) : ProbeRepository {
    val saved = MutableStateFlow(probes)
    private var nextId = (probes.maxOfOrNull { it.id } ?: 0) + 1
    override fun observeAll(): Flow<List<Probe>> = saved
    override suspend fun getAll() = saved.value
    override suspend fun add(question: String, noteId: Long): Long =
        nextId++.also { saved.value = saved.value + Probe(it, question.trim(), noteId) }
    override suspend fun delete(id: Long) { saved.value = saved.value.filterNot { it.id == id } }
}
