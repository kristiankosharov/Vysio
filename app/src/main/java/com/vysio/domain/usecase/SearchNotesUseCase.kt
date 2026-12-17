package com.vysio.domain.usecase

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.data.repository.NoteIndexRepository
import com.vysio.data.repository.NoteRepository
import com.vysio.domain.model.Hit
import com.vysio.domain.model.SearchMode
import com.vysio.domain.model.SearchResult
import javax.inject.Inject

/** Searches the stored pieces of every note: by words, by meaning, or both fused. */
class SearchNotesUseCase @Inject constructor(
    private val index: NoteIndexRepository,
    private val embeddings: EmbeddingRepository,
    private val notes: NoteRepository,
) {
    /** The best piece of each of the top [k] notes. */
    suspend fun hits(query: String, mode: SearchMode, k: Int = 5): EmbeddingOutcome<List<Hit>> {
        if (!embeddings.hasModel()) return EmbeddingOutcome.ModelMissing(embeddings.modelFolder) // no model, no index
        // The question uses forQuery; the notes were stored with forDocument. Words mode needs no vector.
        val vector = if (mode == SearchMode.WORDS) null else when (val q = embeddings.forQuery(query)) {
            is EmbeddingOutcome.Done -> q.value
            is EmbeddingOutcome.ModelMissing -> return q
            is EmbeddingOutcome.Failed -> return q
        }
        return EmbeddingOutcome.Done(rank(scoreChunks(vector, queryWords(query), index.chunks()), mode, k))
    }

    /** The same, with each hit's note. A hit whose note is gone is skipped. */
    suspend operator fun invoke(query: String, mode: SearchMode, k: Int = 5): EmbeddingOutcome<List<SearchResult>> =
        when (val found = hits(query, mode, k)) {
            is EmbeddingOutcome.Done -> {
                val byId = notes.getAll().associateBy { it.id }
                EmbeddingOutcome.Done(found.value.mapNotNull { hit -> byId[hit.noteId]?.let { SearchResult(it, hit) } })
            }
            is EmbeddingOutcome.ModelMissing -> found
            is EmbeddingOutcome.Failed -> found
        }
}
