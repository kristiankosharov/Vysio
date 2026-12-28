package com.vysio.domain.usecase

import com.vysio.data.cost.CostMeter
import com.vysio.data.cost.spentOn
import com.vysio.data.exam.examNotes
import com.vysio.data.index.IndexScheduler
import com.vysio.data.repository.ExamHistoryRepository
import com.vysio.data.repository.LabScores
import com.vysio.data.repository.NoteIndexRepository
import com.vysio.data.repository.NoteRepository
import com.vysio.data.repository.AiHealthRepository
import com.vysio.domain.model.evilNotes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Week 4 in four numbers. Null: not measured yet (no exam run, no defended attack run, no call). */
data class ProductionNumbers(
    val examScore: Pair<Int, Int>? = null,
    val attacksHeld: Pair<Int, Int>? = null,
    val spentToday: Double = 0.0,
    val dailyLimit: Double = CostMeter.DEFAULT_LIMIT_EUR,
    val p90Ms: Long? = null,
    val demoNotes: Int = 0,
)

/** The ten exam notes and the first three attack notes. Demo mode adds these, marked as demo. */
val demoNotes = examNotes + evilNotes.take(3)

class ProductionUseCase @Inject constructor(
    private val history: ExamHistoryRepository,
    private val scores: LabScores,
    private val meter: CostMeter,
    private val health: AiHealthRepository,
    private val notes: NoteRepository,
    private val index: NoteIndexRepository,
    private val scheduler: IndexScheduler,
) {
    fun observe(): Flow<ProductionNumbers> = combine(
        flow { emit(history.runs().lastOrNull()?.let { it.score to it.total }) },
        scores.lastAttacks,
        meter.snapshot,
        health.observeCalls().map { calls -> calls.takeIf { it.isNotEmpty() }?.let { health(it).p90Ms } },
        notes.observeAll().map { all -> all.count { it.demo } },
    ) { exam, attacks, meter, p90, demo ->
        ProductionNumbers(exam, attacks, meter.calls.spentOn(meter.today), meter.dailyLimitEur, p90, demo)
    }

    /** Adds the demo notes once, marked as demo, then indexes them for search. */
    suspend fun fillDemo() {
        if (notes.getAll().any { it.demo }) return
        val now = System.currentTimeMillis()
        demoNotes.forEachIndexed { i, n -> notes.insert(n.copy(id = 0, demo = true, createdAt = now - i)) }
        scheduler.indexSoon()
    }

    /** Removes only the demo notes, and their search pieces. Real notes are never touched. */
    suspend fun clearDemo(): Int {
        val ids = notes.deleteDemo()
        ids.forEach { index.remove(it) }
        return ids.size
    }
}
