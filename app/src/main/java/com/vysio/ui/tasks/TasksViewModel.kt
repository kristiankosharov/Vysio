package com.vysio.ui.tasks

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.Task
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.isOverdue
import com.vysio.domain.usecase.ManageTasksUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

data class TaskRow(val task: Task, val overdue: Boolean)

/** [rows] is null until the list has loaded. */
@Immutable
data class TasksState(val rows: List<TaskRow>? = null)

@HiltViewModel
class TasksViewModel internal constructor(
    private val tasks: ManageTasksUseCase,
    private val clock: Clock,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        tasks: ManageTasksUseCase,
        clock: Clock,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(tasks, clock, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val all = tasks.observe()

    val state: State<TasksState> = transform(
        initialValue = TasksState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val list by all.collectAsState(initial = null)
        val today = LocalDate.now(clock)
        TasksState(list?.map { TaskRow(it, it.isOverdue(today)) })
    }

    fun setDone(id: Long, done: Boolean) {
        viewModelScope.launch { tasks.setDone(id, done) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { tasks.delete(id) }
    }
}
