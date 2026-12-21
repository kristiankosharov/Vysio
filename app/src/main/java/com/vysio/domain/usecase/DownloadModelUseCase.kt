package com.vysio.domain.usecase

import com.vysio.data.model.EMBEDDING_MODEL
import com.vysio.data.model.ModelSpec
import com.vysio.data.model.ModelState
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.data.repository.ModelDownloadRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The meaning model's download: watch it, start it, stop it. Stopping keeps the bytes, so the next start resumes. */
class DownloadModelUseCase @Inject constructor(
    private val downloads: ModelDownloadRepository,
    private val embeddings: EmbeddingRepository,
) {
    val model: ModelSpec get() = EMBEDDING_MODEL

    /** The model folder while no model is on the phone (downloaded or pushed with adb), else null. */
    fun missingModelFolder(): String? = if (embeddings.hasModel()) null else embeddings.modelFolder

    fun state(): Flow<ModelState> = downloads.state()
    fun start() = downloads.start()
    fun cancel() = downloads.cancel()
}
