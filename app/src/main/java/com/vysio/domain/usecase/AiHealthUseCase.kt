package com.vysio.domain.usecase

import kotlin.math.ceil
import com.vysio.data.model.AiCall
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.data.model.Outcome
import com.vysio.data.repository.AiHealthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/**
 * The numbers a production team checks every morning. [failRate] counts every call that didn't give the user an
 * answer; [errors], [empty], [blocked] and [overBudget] split it, so a budget stop isn't mistaken for a crash.
 */
data class Health(
    val calls: Int = 0,
    val failRate: Double = 0.0,
    val p50Ms: Long = 0,
    val p90Ms: Long = 0,
    val eur: Double = 0.0,
    val errors: Int = 0,
    val empty: Int = 0,
    val blocked: Int = 0,
    val overBudget: Int = 0,
) {
    /** Amber: more than 1 call in 20 failed, or 1 in 10 took over 3 seconds. */
    val worrying get() = failRate > MAX_FAIL_RATE || p90Ms > MAX_P90_MS

    companion object {
        const val MAX_FAIL_RATE = 0.05
        const val MAX_P90_MS = 3_000L
    }
}

/**
 * Nearest rank on the sorted times: the smallest time at least [p] of the calls took no longer than. p90 of 10 calls is
 * the 9th; of 2 calls it is the slower one, so a few calls never hide the slow tail.
 */
fun percentile(sortedMs: List<Long>, p: Double): Long =
    if (sortedMs.isEmpty()) 0L else sortedMs[(ceil(p * sortedMs.size).toInt() - 1).coerceIn(0, sortedMs.lastIndex)]

fun health(calls: List<AiCall>): Health {
    val ms = calls.map { it.ms }.sorted()
    fun count(o: Outcome) = calls.count { it.outcome == o }
    return Health(
        calls = calls.size,
        failRate = if (calls.isEmpty()) 0.0 else calls.count { it.outcome != Outcome.OK }.toDouble() / calls.size,
        p50Ms = percentile(ms, 0.5),
        p90Ms = percentile(ms, 0.9),
        eur = calls.sumOf { it.eur },
        errors = count(Outcome.ERROR),
        empty = count(Outcome.EMPTY),
        blocked = count(Outcome.BLOCKED),
        overBudget = count(Outcome.OVER_BUDGET),
    )
}

/** Thumbs up and down, and why. [reasons] biggest first. */
data class FeedbackSummary(val up: Int = 0, val down: Int = 0, val reasons: List<Pair<FeedbackReason, Int>> = emptyList())

fun summarize(feedback: List<Feedback>) = FeedbackSummary(
    up = feedback.count { it.helpful },
    down = feedback.count { !it.helpful },
    reasons = feedback.mapNotNull { it.why }.groupingBy { it }.eachCount().toList().sortedByDescending { it.second },
)

/** What the AI health screen shows. [shown]: the calls under the feature filter, newest first. */
data class HealthReport(
    val overall: Health = Health(),
    val byFeature: List<Pair<Feature, Health>> = emptyList(),
    val features: List<Feature> = emptyList(),
    val shown: List<AiCall> = emptyList(),
    val shownHealth: Health = Health(),
    val feedback: FeedbackSummary = FeedbackSummary(),
)

/** [filter] null: every feature. Features with the most calls first. */
fun healthReport(calls: List<AiCall>, feedback: List<Feedback>, filter: Feature?): HealthReport {
    val groups = calls.groupBy { it.feature }.toList().sortedByDescending { it.second.size }
    val shown = calls.filter { filter == null || it.feature == filter }
    return HealthReport(
        overall = health(calls),
        byFeature = groups.map { (f, c) -> f to health(c) },
        features = groups.map { it.first },
        shown = shown.asReversed(),
        shownHealth = health(shown),
        feedback = summarize(feedback),
    )
}

class AiHealthUseCase @Inject constructor(private val repo: AiHealthRepository) {
    fun calls(): Flow<List<AiCall>> = repo.observeCalls()

    fun observe(filter: () -> Feature?): Flow<HealthReport> =
        combine(repo.observeCalls(), repo.observeFeedback()) { c, f -> healthReport(c, f, filter()) }

    fun reportFor(calls: List<AiCall>, feedback: List<Feedback>, filter: Feature?) = healthReport(calls, feedback, filter)

    fun feedback(): Flow<List<Feedback>> = repo.observeFeedback()

    /** A thumbs down without a reason is still worth counting. */
    fun send(feedback: Feedback) = repo.send(feedback)
}
