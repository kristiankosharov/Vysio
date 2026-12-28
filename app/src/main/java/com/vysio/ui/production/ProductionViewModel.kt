package com.vysio.ui.production

import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.usecase.ProductionNumbers
import com.vysio.domain.usecase.ProductionUseCase
import com.vysio.domain.usecase.demoNotes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [busy] while demo notes are being added or cleared. */
@Immutable
data class ProductionState(val numbers: ProductionNumbers = ProductionNumbers(), val busy: Boolean = false, val message: String? = null)

@HiltViewModel
class ProductionViewModel internal constructor(
    private val production: ProductionUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        production: ProductionUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(production, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val numbers = production.observe()
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)

    val state: State<ProductionState> = transform(
        initialValue = ProductionState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val n by numbers.collectAsState(initial = ProductionNumbers())
        ProductionState(n, busy, message)
    }

    /** On: the exam and attack notes, marked as demo. Off: only those are removed. */
    fun setDemo(on: Boolean) = work { if (on) { production.fillDemo(); "Added ${demoNotes.size} demo notes." } else clearLine(production.clearDemo()) }

    fun clearDemo() = work { clearLine(production.clearDemo()) }

    private fun clearLine(n: Int) = if (n == 1) "Removed 1 demo note." else "Removed $n demo notes. Your own notes weren't touched."

    private fun work(job: suspend () -> String) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try { message = job() } finally { busy = false }
        }
    }
}
