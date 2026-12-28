package com.vysio.ui.costs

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
import com.vysio.domain.usecase.CostReport
import com.vysio.domain.usecase.CostsUseCase
import com.vysio.domain.usecase.monthlyCost
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

/** [users] and [questions] are what was typed; [monthly] is null until both are numbers and an answer has a price. */
@Immutable
data class CostsState(
    val report: CostReport = CostReport(),
    val users: String = "1000",
    val questions: String = "50",
    val monthly: Double? = null,
)

@HiltViewModel
class CostsViewModel internal constructor(
    private val costs: CostsUseCase,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        costs: CostsUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(costs, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val reports = costs.observe()
    private var usersText by mutableStateOf("1000")
    private var questionsText by mutableStateOf("50")

    val state: State<CostsState> = transform(
        initialValue = CostsState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val report by reports.collectAsState(initial = CostReport())
        val u = usersText.toIntOrNull()
        val q = questionsText.toIntOrNull()
        val monthly = if (u != null && q != null) report.perAnswer?.let { monthlyCost(u, q, it) } else null
        CostsState(report, usersText, questionsText, monthly)
    }

    fun setUsers(text: String) { usersText = text.filter(Char::isDigit).take(9) }

    fun setQuestions(text: String) { questionsText = text.filter(Char::isDigit).take(6) }

    /** To see the budget stop a call without spending two cents first. */
    fun setDailyLimit(eur: Double) = costs.setDailyLimit(eur)
}
