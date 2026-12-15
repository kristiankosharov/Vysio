package com.vysio.ui.snap

import androidx.appstate.transform.transform
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.PhotoReading
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.NoteDraft
import com.vysio.domain.usecase.DiscardPhotoUseCase
import com.vysio.domain.usecase.ObserveNotesUseCase
import com.vysio.domain.usecase.ReadPhotoUseCase
import com.vysio.domain.usecase.SaveNoteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * [scope] becomes viewModelScope (cancelled in onCleared). Tests pass their own scope and dispatcher,
 * as in the AppState docs; Hilt uses the @Inject constructor below.
 */
@HiltViewModel
class SnapViewModel internal constructor(
    observeNotes: ObserveNotesUseCase,
    private val readPhoto: ReadPhotoUseCase,
    private val saveNote: SaveNoteUseCase,
    private val discardPhoto: DiscardPhotoUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        observeNotes: ObserveNotesUseCase,
        readPhoto: ReadPhotoUseCase,
        saveNote: SaveNoteUseCase,
        discardPhoto: DiscardPhotoUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(
        observeNotes, readPhoto, saveNote, discardPhoto, stateDispatcher,
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    )

    // The one thing this ViewModel decides. Only written here, on the main thread.
    // Lives in the ViewModel, so a rotation keeps the review (and a read in progress).
    private var snap by mutableStateOf<SnapUiState>(SnapUiState.Idle)

    private val notes = observeNotes() // cold Room Flow, created once

    /**
     * Everything the screen shows. AppState's transform re-runs this block whenever a state it
     * reads changes (snap) or the collected Flow emits (notes), on [stateDispatcher], and skips
     * equal results. It runs for as long as the ViewModel's scope.
     */
    val state: State<AppState> = transform(
        initialValue = AppState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val notes by notes.collectAsState(initial = emptyList())
        AppState(notes = notes, snap = snap)
    }

    private var lastUri: String? = null
    private var job: Job? = null

    fun onPhoto(uri: String) {
        lastUri = uri
        job?.cancel()
        snap = SnapUiState.Reading
        job = viewModelScope.launch {
            snap = when (val reading = readPhoto(uri)) {
                is PhotoReading.Read -> SnapUiState.Review(reading.note, reading.unsure)
                PhotoReading.Unreadable -> SnapUiState.Unreadable
                is PhotoReading.Failed -> SnapUiState.Error(reading.error)
            }
        }
    }

    fun retry() {
        lastUri?.let(::onPhoto) ?: close()
    }

    fun save(draft: NoteDraft) {
        val review = snap as? SnapUiState.Review ?: return
        snap = SnapUiState.Idle // first, so a double tap can't save twice
        viewModelScope.launch { saveNote(review.note, draft) }
    }

    fun discard() {
        val review = snap as? SnapUiState.Review ?: return
        snap = SnapUiState.Idle
        viewModelScope.launch { discardPhoto(review.note.photoPath) }
    }

    /** Leave Reading, Unreadable or Error without saving anything. */
    fun close() {
        job?.cancel()
        snap = SnapUiState.Idle
    }
}
