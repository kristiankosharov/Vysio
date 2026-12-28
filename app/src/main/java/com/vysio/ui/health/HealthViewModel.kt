package com.vysio.ui.health

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.Feature
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.usecase.AiHealthUseCase
import com.vysio.domain.usecase.HealthReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

/** [filter] null: every feature. */
@Immutable
data class HealthState(val report: HealthReport = HealthReport(), val filter: Feature? = null)

@HiltViewModel
class HealthViewModel internal constructor(
    private val health: AiHealthUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        health: AiHealthUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(health, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val calls = health.calls()
    private val feedback = health.feedback()
    private var feature by mutableStateOf<Feature?>(null)

    val state: State<HealthState> = transform(
        initialValue = HealthState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val c by calls.collectAsState(initial = emptyList())
        val f by feedback.collectAsState(initial = emptyList())
        HealthState(health.reportFor(c, f, feature), feature)
    }

    /** The same chip again shows every feature. */
    fun filter(to: Feature?) { feature = if (to == feature) null else to }
}
