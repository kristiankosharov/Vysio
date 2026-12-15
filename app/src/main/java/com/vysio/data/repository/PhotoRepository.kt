package com.vysio.data.repository

import com.vysio.data.model.PhotoReading

interface PhotoRepository {
    /** Reads the photo at [uri] (a content:// uri as text), keeps a small copy, and asks Gemini for a note. */
    suspend fun read(uri: String): PhotoReading

    /** Deletes the app's own copy of a photo that won't be saved. */
    suspend fun delete(photoPath: String)
}
