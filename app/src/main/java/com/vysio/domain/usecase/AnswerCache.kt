package com.vysio.domain.usecase

import com.vysio.data.embedding.cosine
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Note
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.domain.model.NotesAnswer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Answers to questions already asked, matched by meaning with Day 16's embeddings: "How much is the rent?"
 * finds the answer to "rent amount?". Zero tokens on a hit. Kept in memory, one for the app.
 * An answer only matches while the notes are the [notesVersion] it was given for, so it never hides a new fact.
 */
@Singleton
class AnswerCache internal constructor(
    private val embed: suspend (String) -> FloatArray?,
    private val threshold: Float = THRESHOLD,
    private val max: Int = 50,
) {
    @Inject constructor(embeddings: EmbeddingRepository) : this(
        embed = { (embeddings.forQuery(it) as? EmbeddingOutcome.Done)?.value },
    )

    private class Entry(val vector: FloatArray, val notesVersion: Long, val answer: NotesAnswer)

    private val entries = ArrayDeque<Entry>()

    /** Null on a miss, or when the question can't be embedded: then Gemini is asked as before. */
    suspend fun get(question: String, notesVersion: Long): NotesAnswer? {
        val v = embed(question) ?: return null
        val best = synchronized(entries) { entries.filter { it.notesVersion == notesVersion } }
            .map { it to cosine(v, it.vector) }
            .maxByOrNull { it.second }
        return best?.takeIf { it.second >= threshold }?.first?.answer
    }

    /** Only answers with proof are kept. "Not in your notes" isn't: a new note may answer it. */
    suspend fun put(question: String, notesVersion: Long, answer: NotesAnswer) {
        if (answer !is NotesAnswer.Grounded) return
        val v = embed(question) ?: return
        synchronized(entries) {
            entries.addLast(Entry(v, notesVersion, answer))
            if (entries.size > max) entries.removeFirst()
        }
    }

    companion object {
        /** Raise it (to 0.95, say) if the cache answers the wrong question. */
        const val THRESHOLD = 0.92f
    }
}

/** Changes whenever a note is added, so old answers stop matching. Notes can't be edited, only added. */
fun notesVersion(notes: List<Note>): Long = notes.size * 1_000_003L + (notes.maxOfOrNull { it.createdAt } ?: 0L)
