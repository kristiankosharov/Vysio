package com.vysio.ui.snap

import com.vysio.data.model.Note
import com.vysio.data.model.PhotoError

sealed interface SnapUiState {
    data object Idle : SnapUiState
    data object Reading : SnapUiState
    /** [note] is what Gemini read; the review screen edits a copy and hands back a NoteDraft. */
    data class Review(val note: Note, val unsure: List<String>) : SnapUiState
    data object Unreadable : SnapUiState
    data class Error(val reason: PhotoError) : SnapUiState
}
