package com.vysio.data.ai

import android.graphics.Bitmap
import android.net.Uri
import com.google.firebase.ai.type.ContentModality
import com.vysio.data.model.Feature
import com.vysio.data.model.SizeResult
import com.vysio.data.photo.PhotoStorage
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/** Experiment: the same photo at three sizes. Image tokens barely change; accuracy does. */
class PhotoSizeExperiment @Inject constructor(
    private val storage: PhotoStorage,
    private val reader: GeminiPhotoReader,
) {
    suspend fun compareSizes(uri: Uri): List<SizeResult> =
        listOf(384, 1024, 2048).map { side ->
            val photo = storage.load(uri, side)
            val bytes = ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.JPEG, 80, it) }
            val start = System.nanoTime()
            val reply = reader.ask(photo, Feature.EXPERIMENT)
            SizeResult(
                maxSide = side,
                kb = bytes.size() / 1024,
                imageTokens = reply.usageMetadata?.promptTokensDetails
                    ?.firstOrNull { it.modality == ContentModality.IMAGE }?.tokenCount,
                ms = (System.nanoTime() - start) / 1_000_000,
                json = reply.text.orEmpty(),
            )
        }
}
