package com.vysio.data.repository

import com.vysio.data.embedding.Embedder
import com.vysio.data.embedding.EmbedderProvider
import com.vysio.data.model.EmbeddingOutcome
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/** Runs the app's one [Embedder], turning a missing model file or a native error into an outcome. */
class EmbeddingRepositoryImpl @Inject constructor(
    private val embedders: EmbedderProvider,
) : EmbeddingRepository {

    override val modelFolder: String get() = embedders.modelFolder

    override val isModelLoaded: Boolean get() = embedders.isLoaded

    override fun hasModel(): Boolean = embedders.embedderOrNull() != null

    override fun modelId(): String? = embedders.embedderOrNull()?.modelId

    override suspend fun forSimilarity(texts: List<String>) = withEmbedder { embedder ->
        texts.map { embedder.forSimilarity(it) }
    }

    override suspend fun forQuery(text: String) = withEmbedder { it.forQuery(text) }

    override suspend fun forDocument(title: String, text: String) = withEmbedder { it.forDocument(title, text) }

    private suspend fun <T> withEmbedder(block: suspend (Embedder) -> T): EmbeddingOutcome<T> {
        val embedder = embedders.embedderOrNull() ?: return EmbeddingOutcome.ModelMissing(embedders.modelFolder)
        return try {
            EmbeddingOutcome.Done(block(embedder))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EmbeddingOutcome.Failed(e.message ?: e::class.java.simpleName)
        }
    }
}
