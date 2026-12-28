package com.vysio.data.cost

import android.util.Log
import com.vysio.data.model.CallCost
import com.vysio.data.model.Feature
import com.vysio.data.model.MeterSnapshot
import com.vysio.data.model.MeteredCall
import com.vysio.data.model.OverBudget
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One meter for the whole app (a Hilt singleton). Every Gemini call is recorded with its feature;
 * [check] runs before a call, so the budget can stop it before any money is spent.
 * Today's total is also kept in [store], so a restart doesn't give the budget back; the list of calls is in memory only.
 * Only [Feature.budgeted] calls count towards [spentToday]: running the exam doesn't use up a user's day.
 */
@Singleton
class CostMeter internal constructor(
    private val today: () -> String,
    private val now: () -> Long,
    private val store: SpendStore,
    dailyLimitEur: Double = DEFAULT_LIMIT_EUR,
    private val log: (String) -> Unit = { Log.i(TAG, it) },
) {
    @Inject constructor(clock: Clock, store: SpendStore) : this(
        today = { LocalDate.now(clock).toString() },
        now = clock::millis,
        store = store,
    )

    private val state = MutableStateFlow(MeterSnapshot(dailyLimitEur = dailyLimitEur, today = today()))

    /** Changes after every call, so a screen can show the spend as it happens. */
    val snapshot: Flow<MeterSnapshot> = state.onStart { load() }

    private val loading = Mutex()
    private var loaded = false

    /** Once, before the first call or the first look: what was spent before the app started. */
    private suspend fun load() = loading.withLock {
        if (!loaded) {
            val before = store.load()
            state.update { it.copy(before = before) }
            loaded = true
        }
    }

    /** The money is spent, so it's written down even if the caller was cancelled meanwhile. */
    suspend fun record(cost: CallCost) = withContext(NonCancellable) {
        load()
        state.update { it.copy(calls = it.calls + MeteredCall(today(), now(), cost), today = today()) }
        log("${cost.feature.name} ${cost.model}: in ${cost.input} (cached ${cost.cached}), out ${cost.output}, €${"%.6f".format(cost.eur)}")
        if (cost.feature.budgeted) store.add(today(), cost.eur)
    }

    /** An answer Vysio gave from its own cache: zero tokens. */
    fun recordFree(feature: Feature) {
        state.update { it.copy(freeAnswers = it.freeAnswers + 1) }
        log("${feature.name}: answered from the cache, €0")
    }

    suspend fun spentToday(): Double {
        load()
        return state.value.spentOn(today())
    }

    /** Stop before the call, not after: after the call the money is already spent. Free for unbudgeted features. */
    suspend fun check(feature: Feature) {
        val spent = spentToday()
        if (feature.budgeted && spent >= state.value.dailyLimitEur) {
            log("${feature.name}: stopped, €${"%.4f".format(spent)} of €${state.value.dailyLimitEur} spent today")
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

/** Only what a user's features spent on [day], before this start of the app included. */
fun MeterSnapshot.spentOn(day: String): Double = (before?.takeIf { it.day == day }?.eur ?: 0.0) + calls.spentOn(day)

/** The same, for these calls only. */
fun List<MeteredCall>.spentOn(day: String): Double = filter { it.day == day && it.cost.feature.budgeted }.sumOf { it.cost.eur }

/** Which feature costs the most, biggest first. Usually not the one you expect. */
fun List<MeteredCall>.byFeature(): List<Pair<Feature, Double>> =
    groupBy({ it.cost.feature }, { it.cost.eur }).mapValues { it.value.sum() }.toList().sortedByDescending { it.second }

/** How much of the input came from Gemini's implicit cache, 0 to 1. */
fun List<MeteredCall>.cacheRate(): Double {
    val input = sumOf { it.cost.input }
    return if (input == 0) 0.0 else sumOf { it.cost.cached }.toDouble() / input
}
