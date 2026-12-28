package com.vysio.testing

import com.vysio.data.cost.CostMeter
import com.vysio.data.cost.SpendStore
import com.vysio.data.model.DaySpend

/** The spend on "disk": give the same one to a second meter and it's the app after a restart. */
class FakeSpendStore(var saved: DaySpend? = null) : SpendStore {
    override suspend fun load() = saved
    override suspend fun add(day: String, eur: Double) {
        saved = DaySpend(day, eur + (saved?.takeIf { it.day == day }?.eur ?: 0.0))
    }
}

/** A meter on a fixed day that logs nothing. */
fun testMeter(limitEur: Double = CostMeter.DEFAULT_LIMIT_EUR, store: SpendStore = FakeSpendStore(), day: () -> String = { "2026-12-28" }) =
    CostMeter(today = day, now = { 0L }, store = store, dailyLimitEur = limitEur, log = {})
