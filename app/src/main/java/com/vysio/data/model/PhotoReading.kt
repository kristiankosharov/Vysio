package com.vysio.data.model

/** What reading a photo produced. Failures are values here, so no Firebase exception leaks out of the data layer. */
sealed interface PhotoReading {
    data class Read(val note: Note, val unsure: List<String>) : PhotoReading
    data object Unreadable : PhotoReading
    data class Failed(val error: PhotoError) : PhotoReading
}

enum class PhotoError { NOT_A_PHOTO, CANT_OPEN, QUOTA, BLOCKED, SERVICE, GARBLED, BUDGET, UNKNOWN }
