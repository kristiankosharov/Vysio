package com.vysio.data.repository

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.IndexedChunk
import com.vysio.data.model.Note

/** Every note cut into pieces, each with a stored vector, so search doesn't embed the notes again. */
interface NoteIndexRepository {
    /** Replaces the note's old pieces. Done holds how many pieces were stored. */
    suspend fun add(note: Note): EmbeddingOutcome<Int>

    /** Indexes every note that isn't indexed yet. Safe to run again and again. Done holds how many. */
    suspend fun catchUp(): EmbeddingOutcome<Int>

    /** Every stored piece made by the current model. Empty with no model. */
    suspend fun chunks(): List<IndexedChunk>

    /** A deleted note's pieces, so search never finds a note that isn't there. */
    suspend fun remove(noteId: Long) {}
}
