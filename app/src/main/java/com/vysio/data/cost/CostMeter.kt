package com.vysio.data.cost

import android.util.Log
import com.vysio.data.model.CallCost
import com.vysio.data.model.Feature
import com.vysio.data.model.MeterSnapshot
import com.vysio.data.model.MeteredCall
import com.vysio.data.model.OverBudget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One meter for the whole app (a Hilt singleton). Every Gemini call is recorded with its feature;
 * [check] runs before a call, so the budget can stop it before any money is spent.
 * Only [Feature.budgeted] calls count towards [spentToday]: running the exam doesn't use up a user's day.
 */
@Singleton
class CostMeter internal constructor(
    private val today: () -> String,
    private val now: () -> Long,
    dailyLimitEur: Double = DEFAULT_LIMIT_EUR,
    private val log: (String) -> Unit = { Log.i(TAG, it) },
) {
    @Inject constructor(clock: Clock) : this(
        today = { LocalDate.now(clock).toString() },
        now = clock::millis,
    )

    private val state = MutableStateFlow(MeterSnapshot(dailyLimitEur = dailyLimitEur, today = today()))

    /** Changes after every call, so a screen can show the spend as it happens. */
    val snapshot: Flow<MeterSnapshot> = state.asStateFlow()

    fun record(cost: CallCost) {
        state.update { it.copy(calls = it.calls + MeteredCall(today(), now(), cost), today = today()) }
        log("${cost.feature.name} ${cost.model}: in ${cost.input} (cached ${cost.cached}), out ${cost.output}, €${"%.6f".format(cost.eur)}")
    }

    /** An answer Vysio gave from its own cache: zero tokens. */
    fun recordFree(feature: Feature) {
        state.update { it.copy(freeAnswers = it.freeAnswers + 1) }
        log("${feature.name}: answered from the cache, €0")
    }

    fun spentToday(): Double = state.value.calls.spentOn(today())

    /** Stop before the call, not after: after the call the money is already spent. Free for unbudgeted features. */
    fun check(feature: Feature) {
        if (feature.budgeted && spentToday() >= state.value.dailyLimitEur) {
            log("${feature.name}: stopped, €${"%.4f".format(spentToday())} of €${state.value.dailyLimitEur} spent today")
            throw OverBudget()
        }
    }

    /** A debug screen can lower the limit to see the budget stop a call. */
    fun setDailyLimit(eur: Double) = state.update { it.copy(dailyLimitEur = eur.coerceAtLeast(0.0)) }

    companion object {
        /** About two cents a day for one user. */
        const val DEFAULT_LIMIT_EUR = 0.02
        private const val TAG = "Cost"
    }
}

/** Only what a user's features spent on [day]. */
fun List<MeteredCall>.spentOn(day: String): Double = filter { it.day == day && it.cost.feature.budgeted }.sumOf { it.cost.eur }

/** Which feature costs the most, biggest first. Usually not the one you expect. */
fun List<MeteredCall>.byFeature(): List<Pair<Feature, Double>> =
    groupBy({ it.cost.feature }, { it.cost.eur }).mapValues { it.value.sum() }.toList().sortedByDescending { it.second }

/** How much of the input came from Gemini's implicit cache, 0 to 1. */
fun List<MeteredCall>.cacheRate(): Double {
    val input = sumOf { it.cost.input }
    return if (input == 0) 0.0 else sumOf { it.cost.cached }.toDouble() / input
}
