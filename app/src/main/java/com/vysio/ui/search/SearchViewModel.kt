package com.vysio.ui.search

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.SearchMode
import com.vysio.domain.model.SearchResult
import com.vysio.domain.usecase.IndexNotesUseCase
import com.vysio.domain.usecase.SearchNotesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Search waits this long after the last key press. */
const val SEARCH_DELAY_MS = 300L

@Immutable
data class SearchState(
    val query: String = "",
    val mode: SearchMode = SearchMode.BOTH,
    val results: List<SearchResult> = emptyList(),
    val searching: Boolean = false,
    val searched: Boolean = false, // a search for this query and mode finished: an empty list means nothing found
    val indexing: Boolean = false,
    val missingModelFolder: String? = null,
    val error: String? = null,
)

@HiltViewModel
class SearchViewModel internal constructor(
    private val search: SearchNotesUseCase,
    private val indexNotes: IndexNotesUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        search: SearchNotesUseCase,
        indexNotes: IndexNotesUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(search, indexNotes, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    // Only written here, on the main thread.
    private var query by mutableStateOf("")
    private var mode by mutableStateOf(SearchMode.BOTH)
    private var results by mutableStateOf(emptyList<SearchResult>())
    private var searching by mutableStateOf(false)
    private var searched by mutableStateOf(false)
    private var indexing by mutableStateOf(false)
    private var missingFolder by mutableStateOf<String?>(null)
    private var error by mutableStateOf<String?>(null)

    val state: State<SearchState> = transform(
        initialValue = SearchState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        SearchState(query, mode, results, searching, searched, indexing, missingFolder, error)
    }

    private var job: Job? = null
    private var prefilled = false

    init {
        indexNotes.soon() // notes saved before search existed, or while the model was missing
        viewModelScope.launch {
            indexNotes.running().collect { running ->
                val finished = indexing && !running
                indexing = running
                if (finished) start(wait = 0) // new pieces: ask again
            }
        }
    }

    fun onQueryChange(text: String) {
        if (text == query) return
        query = text
        start(wait = SEARCH_DELAY_MS)
    }

    /** Opened with words already (from Ask's "Search instead"): search them at once. Only the first time. */
    fun prefill(text: String) {
        if (prefilled || text.isBlank()) return
        prefilled = true
        query = text
        start(wait = 0)
    }

    fun onModeChange(newMode: SearchMode) {
        if (newMode == mode) return
        mode = newMode
        start(wait = 0)
    }

    /** Looks for the model file again, e.g. after `adb push`, and indexes with it. */
    fun recheckModel() {
        missingFolder = null
        indexNotes.soon()
        start(wait = 0)
    }

    /** Cancels the search in flight, so an old answer can never replace a newer one. */
    private fun start(wait: Long) {
        job?.cancel()
        error = null
        searched = false
        if (query.isBlank()) {
            results = emptyList()
            searching = false
            return
        }
        searching = true
        val text = query
        val by = mode
        job = viewModelScope.launch {
            delay(wait)
            when (val found = search(text, by)) {
                is EmbeddingOutcome.Done -> { results = found.value; missingFolder = null }
                is EmbeddingOutcome.ModelMissing -> { results = emptyList(); missingFolder = found.folder }
                is EmbeddingOutcome.Failed -> { results = emptyList(); error = found.message }
            }
            searching = false
            searched = true
        }
    }
}
