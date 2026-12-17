package com.vysio.ui.search

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Note
import com.vysio.data.model.Probe
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.SearchTestReport
import com.vysio.domain.usecase.ManageProbesUseCase
import com.vysio.domain.usecase.ObserveNotesUseCase
import com.vysio.domain.usecase.RunSearchTestUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A test question with the title of the note it expects ("?" if that note is gone). */
data class ProbeRow(val probe: Probe, val noteTitle: String)

@Immutable
data class SearchTestState(
    val probes: List<ProbeRow> = emptyList(),
    val notes: List<Note> = emptyList(), // to pick the right note from
    val running: Boolean = false,
    val report: SearchTestReport? = null,
    val missingModelFolder: String? = null,
    val error: String? = null,
)

@HiltViewModel
class SearchTestViewModel internal constructor(
    private val probes: ManageProbesUseCase,
    private val runTest: RunSearchTestUseCase,
    observeNotes: ObserveNotesUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        probes: ManageProbesUseCase,
        runTest: RunSearchTestUseCase,
        observeNotes: ObserveNotesUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(probes, runTest, observeNotes, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private var running by mutableStateOf(false)
    private var report by mutableStateOf<SearchTestReport?>(null)
    private var missingFolder by mutableStateOf<String?>(null)
    private var error by mutableStateOf<String?>(null)

    private val savedProbes = probes.observe()
    private val notes = observeNotes()

    val state: State<SearchTestState> = transform(
        initialValue = SearchTestState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val probes by savedProbes.collectAsState(initial = emptyList())
        val notes by notes.collectAsState(initial = emptyList())
        val titles = notes.associate { it.id to it.title }
        SearchTestState(
            probes = probes.map { ProbeRow(it, titles[it.noteId] ?: "?") },
            notes = notes,
            running = running,
            report = report,
            missingModelFolder = missingFolder,
            error = error,
        )
    }

    fun add(question: String, noteId: Long) {
        viewModelScope.launch { probes.add(question, noteId) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { probes.delete(id) }
    }

    fun run() {
        if (running) return
        running = true
        error = null
        viewModelScope.launch {
            when (val outcome = runTest()) {
                is EmbeddingOutcome.Done -> { report = outcome.value; missingFolder = null }
                is EmbeddingOutcome.ModelMissing -> missingFolder = outcome.folder
                is EmbeddingOutcome.Failed -> error = outcome.message
            }
            running = false
        }
    }
}
