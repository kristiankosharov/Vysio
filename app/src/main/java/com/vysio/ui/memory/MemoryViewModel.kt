package com.vysio.ui.memory

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.usecase.ManageMemoryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

/** [facts] is null until loaded; oldest first. */
@Immutable
data class MemoryState(val facts: List<String>? = null)

@HiltViewModel
class MemoryViewModel internal constructor(
    private val memory: ManageMemoryUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        memory: ManageMemoryUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(memory, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val facts = memory.observe()

    val state: State<MemoryState> = transform(
        initialValue = MemoryState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val list by facts.collectAsState(initial = null)
        MemoryState(list)
    }

    fun forget(fact: String) = memory.forget(fact)
    fun forgetAll() = memory.forgetAll()
}
