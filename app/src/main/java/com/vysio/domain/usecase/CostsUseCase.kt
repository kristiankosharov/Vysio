package com.vysio.domain.usecase

import com.vysio.data.cost.CostMeter
import com.vysio.data.cost.byFeature
import com.vysio.data.cost.cacheRate
import com.vysio.data.cost.spentOn
import com.vysio.data.model.Feature
import com.vysio.data.model.MeterSnapshot
import com.vysio.data.model.MeteredCall
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** One feature's share of everything spent, 0 to 1. */
data class FeatureSpend(val feature: Feature, val eur: Double, val share: Double)

/** What the Costs screen shows. All money in euros. */
data class CostReport(
    val spentToday: Double = 0.0,
    val dailyLimit: Double = CostMeter.DEFAULT_LIMIT_EUR,
    val features: List<FeatureSpend> = emptyList(),
    val cacheRate: Double = 0.0,
    val freeAnswers: Int = 0,
    val perAnswer: Double? = null, // null until a notes answer has been paid for
    val answers: Int = 0,
    val lastCalls: List<MeteredCall> = emptyList(), // newest first
)

/** The features that answer from notes: the user's askNotes and the exam's, the same pipeline. */
private val answerFeatures = setOf(Feature.ASK_NOTES, Feature.EXAM, Feature.ATTACKS)

fun report(s: MeterSnapshot): CostReport {
    val total = s.calls.sumOf { it.cost.eur }
    val paid = s.calls.filter { it.cost.feature in answerFeatures }
    val answers = paid.size + s.freeAnswers
    return CostReport(
        spentToday = s.calls.spentOn(s.today),
        dailyLimit = s.dailyLimitEur,
        features = s.calls.byFeature().map { (f, eur) -> FeatureSpend(f, eur, if (total > 0) eur / total else 0.0) },
        cacheRate = s.calls.cacheRate(),
        freeAnswers = s.freeAnswers,
        // Free answers count: they bring the average down, as they would for a real user.
        perAnswer = if (paid.isEmpty()) null else paid.sumOf { it.cost.eur } / answers,
        answers = answers,
        lastCalls = s.calls.takeLast(20).asReversed(),
    )
}

/** "What if": [users] each asking [questionsPerDay] for 30 days. */
fun monthlyCost(users: Int, questionsPerDay: Int, perAnswer: Double): Double = users * questionsPerDay * 30 * perAnswer

class CostsUseCase @Inject constructor(private val meter: CostMeter) {
    fun observe(): Flow<CostReport> = meter.snapshot.map(::report)

    fun setDailyLimit(eur: Double) = meter.setDailyLimit(eur)
}
