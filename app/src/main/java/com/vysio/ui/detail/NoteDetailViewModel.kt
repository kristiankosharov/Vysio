package com.vysio.ui.detail

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.Note
import com.vysio.di.DefaultDispatcher
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.domain.model.SimilarNote
import com.vysio.domain.usecase.FindSimilarNotesUseCase
import com.vysio.domain.usecase.GetNoteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SimilarState {
    /** [firstLoad]: the model is loading for the first time, which takes a few seconds. */
    data class Loading(val firstLoad: Boolean) : SimilarState
    data class Found(val notes: List<SimilarNote>) : SimilarState
    data class ModelMissing(val folder: String) : SimilarState
    data class Failed(val message: String) : SimilarState
}

@Immutable
data class NoteDetailState(
    val loading: Boolean = true, // the note isn't read from Room yet
    val note: Note? = null,      // null once loaded: the note is gone
    val similar: SimilarState = SimilarState.Loading(firstLoad = false),
)

/**
 * One per note (the screen keys it by id). It reads the note once rather than observing Room,
 * so a ViewModel left behind after going back holds no live query.
 */
@HiltViewModel
class NoteDetailViewModel internal constructor(
    private val getNote: GetNoteUseCase,
    private val findSimilar: FindSimilarNotesUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        getNote: GetNoteUseCase,
        findSimilar: FindSimilarNotesUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(getNote, findSimilar, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private var noteId: Long? = null
    private var loading by mutableStateOf(true)
    private var note by mutableStateOf<Note?>(null)
    private var similar by mutableStateOf<SimilarState>(SimilarState.Loading(firstLoad = false))
    private var job: Job? = null

    val state: State<NoteDetailState> = transform(
        initialValue = NoteDetailState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        NoteDetailState(loading = loading, note = note, similar = similar)
    }

    /** Shows this note. Safe to call again with the same id (e.g. after a rotation). */
    fun show(id: Long) {
        if (noteId == id) return
        noteId = id
        viewModelScope.launch {
            note = getNote(id)
            loading = false
        }
        refreshSimilar()
    }

    /** Embeds the notes again: after an error, or after the model file was pushed. */
    fun refreshSimilar() {
        val id = noteId ?: return
        job?.cancel()
        similar = SimilarState.Loading(firstLoad = !findSimilar.modelLoaded)
        job = viewModelScope.launch {
            similar = when (val outcome = findSimilar(id)) {
                is EmbeddingOutcome.Done -> SimilarState.Found(outcome.value)
                is EmbeddingOutcome.ModelMissing -> SimilarState.ModelMissing(outcome.folder)
                is EmbeddingOutcome.Failed -> SimilarState.Failed(outcome.message)
            }
        }
    }
}
