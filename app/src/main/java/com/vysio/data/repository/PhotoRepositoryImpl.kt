package com.vysio.data.repository

import android.graphics.ImageDecoder
import androidx.core.net.toUri
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.vysio.data.ai.GeminiPhotoReader
import com.vysio.data.ai.parseNote
import com.vysio.data.photo.PhotoStorage
import com.vysio.data.model.OverBudget
import com.vysio.data.model.PhotoError
import com.vysio.data.model.PhotoReading
import kotlinx.coroutines.CancellationException
import org.json.JSONException
import java.io.FileNotFoundException
import javax.inject.Inject

class PhotoRepositoryImpl @Inject constructor(
    private val storage: PhotoStorage,
    private val reader: GeminiPhotoReader,
) : PhotoRepository {

    override suspend fun read(uri: String): PhotoReading = try {
        val photo = storage.load(uri.toUri())
        val json = reader.ask(photo).text.orEmpty()
        val path = storage.save(photo)
        val reading = try {
            parseNote(json, path)
        } catch (e: Exception) {
            storage.delete(path)
            throw e
        }
        // No note will point at the copy of an unreadable photo, so don't keep it.
        if (reading is PhotoReading.Unreadable) storage.delete(path)
        reading
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PhotoReading.Failed(e.toPhotoError())
    }

    override suspend fun delete(photoPath: String) = storage.delete(photoPath)
}

/** Firebase and platform exceptions stop here; the domain only sees PhotoError. */
internal fun Throwable.toPhotoError(): PhotoError = when (this) {
    is OverBudget -> PhotoError.BUDGET
    is ImageDecoder.DecodeException -> PhotoError.NOT_A_PHOTO
    is FileNotFoundException, is SecurityException -> PhotoError.CANT_OPEN
    is QuotaExceededException -> PhotoError.QUOTA
    is PromptBlockedException -> PhotoError.BLOCKED
    is FirebaseAIException -> PhotoError.SERVICE
    is JSONException -> PhotoError.GARBLED
    else -> PhotoError.UNKNOWN
}
