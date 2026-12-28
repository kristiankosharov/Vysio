package com.vysio.testing

import com.vysio.data.cost.CostMeter

/** A meter on a fixed day that logs nothing. */
fun testMeter(limitEur: Double = CostMeter.DEFAULT_LIMIT_EUR, day: () -> String = { "2026-12-28" }) =
    CostMeter(today = day, now = { 0L }, dailyLimitEur = limitEur, log = {})
