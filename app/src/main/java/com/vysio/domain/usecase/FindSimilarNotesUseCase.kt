package com.vysio.domain.usecase

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.map
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.data.repository.NoteRepository
import com.vysio.domain.model.SIMILAR_LIMIT
import com.vysio.domain.model.SimilarNote
import javax.inject.Inject

/** Up to three notes that mean nearly the same as this one, scoring at least [SIMILAR_LIMIT]. */
class FindSimilarNotesUseCase @Inject constructor(
    private val notes: NoteRepository,
    private val embeddings: EmbeddingRepository,
) {
    /** False until the model has loaded once: the first search will be slow. */
    val modelLoaded: Boolean get() = embeddings.isModelLoaded

    suspend operator fun invoke(noteId: Long, limit: Float = SIMILAR_LIMIT): EmbeddingOutcome<List<SimilarNote>> {
        val note = notes.getById(noteId) ?: return EmbeddingOutcome.Done(emptyList())
        return similarNotes(note, notes.getAll(), embeddings).map { found -> found.filter { it.score >= limit } }
    }
}
