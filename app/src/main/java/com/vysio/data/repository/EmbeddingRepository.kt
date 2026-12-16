package com.vysio.data.repository

import com.vysio.data.model.EmbeddingOutcome

/**
 * Text in, vectors of length 1 out, from the model on the phone. The dot product of two vectors
 * is their similarity. Every call says when the model file is missing instead of throwing.
 */
interface EmbeddingRepository {
    /** Where the model file goes: shown in the adb command when it is missing. */
    val modelFolder: String

    /** False until the model has loaded once: the first request is slow. */
    val isModelLoaded: Boolean

    fun hasModel(): Boolean

    /** Store this with each vector: vectors from different models can't be compared. Null with no model. */
    fun modelId(): String?

    /** One vector per text, in order, for comparing texts with each other. */
    suspend fun forSimilarity(texts: List<String>): EmbeddingOutcome<List<FloatArray>>

    /** A search query, to compare against [forDocument] vectors. */
    suspend fun forQuery(text: String): EmbeddingOutcome<FloatArray>

    /** A stored item to be found by [forQuery]. */
    suspend fun forDocument(title: String, text: String): EmbeddingOutcome<FloatArray>
}
