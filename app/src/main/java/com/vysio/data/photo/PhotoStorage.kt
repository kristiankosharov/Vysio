package com.vysio.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.vysio.core.image.decodeScaled
import com.vysio.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotoStorage @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {
    suspend fun load(uri: Uri, maxSide: Int = 1536): Bitmap = withContext(io) {
        decodeScaled(ImageDecoder.createSource(context.contentResolver, uri), maxSide)
    }

    // The picker's link stops working later, so keep your own small copy.
    suspend fun save(photo: Bitmap): String = withContext(io) {
        val file = File(context.filesDir, "photo-${System.currentTimeMillis()}.jpg")
        file.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        file.absolutePath
    }

    suspend fun delete(path: String) {
        withContext(io) { File(path).delete() }
    }
}
