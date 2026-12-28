package com.vysio.data.embedding

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.InputData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Turns text into a vector of length 1, so the dot product of two vectors is their similarity.
 * Each function adds the prefix the model expects, so the rest of the app can't forget it.
 */
interface Embedder {
    /** Vectors from different models can't be compared, so store this with each vector. */
    val modelId: String

    /** True once the model is loaded: the next call will be fast. */
    val isReady: Boolean

    suspend fun forSimilarity(text: String): FloatArray
    suspend fun forQuery(text: String): FloatArray
    suspend fun forDocument(title: String, text: String): FloatArray
    suspend fun close()
}

/** Runs [open]; if it throws, [close] frees what was already allocated, so a retry doesn't leak a native engine. */
internal inline fun <T> T.openOrClose(open: (T) -> Unit, close: (T) -> Unit): T {
    try {
        open(this)
    } catch (e: Throwable) {
        runCatching { close(this) }
        throw e
    }
    return this
}

/**
 * The embedding model, run on the phone by LiteRT-LM. The first call loads the model, so it is
 * slow; later calls are fast. The Mutex lets one request run at a time.
 */
class LiteRtEmbedder(private val model: File, private val cacheDir: File) : Embedder {
    private var engine: EmbeddingEngine? = null
    private val lock = Mutex() // one request at a time

    override val modelId = "${model.name}:${model.length()}"

    override val isReady: Boolean get() = engine != null

    private fun readyEngine(): EmbeddingEngine = engine ?: EmbeddingEngine(
        EmbeddingEngineConfig(
            modelPath = model.absolutePath,
            backend = Backend.CPU(),
            cacheDir = cacheDir.absolutePath,
        )
    ).openOrClose(open = { it.initialize() }, close = { it.close() }).also { engine = it }

    private suspend fun embed(input: String): FloatArray = withContext(Dispatchers.Default) {
        lock.withLock {
            normalize(readyEngine().computeEmbedding(listOf(InputData.Text(input))).embedding)
        }
    }

    // The prefix tells the model what the text is for.
    override suspend fun forSimilarity(text: String) = embed("task: sentence similarity | query: ${text.trim()}")
    override suspend fun forQuery(text: String) = embed("task: search result | query: ${text.trim()}")
    override suspend fun forDocument(title: String, text: String) =
        embed("title: ${title.ifBlank { "none" }} | text: ${text.trim()}")

    override suspend fun close() = lock.withLock { engine?.close(); engine = null }
}
