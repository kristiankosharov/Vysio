package com.vysio.ui.snap

import androidx.compose.runtime.Immutable
import com.vysio.data.model.Note

/** Everything the screen shows, in one immutable value. The ViewModel replaces it with copy(). */
@Immutable
data class AppState(
    val notes: List<Note> = emptyList(),    // newest first
    val snap: SnapUiState = SnapUiState.Idle,
)
