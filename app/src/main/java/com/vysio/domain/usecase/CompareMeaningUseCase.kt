package com.vysio.domain.usecase

import com.vysio.data.embedding.dot
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.map
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.domain.model.ScoredPair
import com.vysio.domain.model.TestPair
import com.vysio.domain.model.testPairs
import javax.inject.Inject

/** The Meaning lab: how close two texts are, and how well the model splits the test pairs. */
class CompareMeaningUseCase @Inject constructor(private val embeddings: EmbeddingRepository) {

    /** The folder for `adb push` while no model file is there, else null. */
    fun missingModelFolder(): String? = if (embeddings.hasModel()) null else embeddings.modelFolder

    val modelLoaded: Boolean get() = embeddings.isModelLoaded

    /** 1 means the same meaning, around 0 means unrelated. */
    suspend fun compare(a: String, b: String): EmbeddingOutcome<Float> =
        embeddings.forSimilarity(listOf(a, b)).map { (first, second) -> dot(first, second) }

    suspend fun scoreTestPairs(pairs: List<TestPair> = testPairs): EmbeddingOutcome<List<ScoredPair>> =
        scorePairs(pairs, embeddings)
}
