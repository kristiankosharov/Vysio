package com.vysio.data.cost

import com.vysio.data.model.CallCost
import com.vysio.data.model.Feature
import com.vysio.data.model.Price

/**
 * Google's pricing page lists US dollars; Vysio counts in euros, so each price is converted once, here.
 * Prices and the rate change: copy today's numbers from ai.google.dev/gemini-api/docs/pricing,
 * never trust old ones (these included: December 2026, 1 USD = 0.93 EUR).
 */
const val EUR_PER_USD = 0.93

private fun fromUsd(input: Double, cachedInput: Double, output: Double) =
    Price(input * EUR_PER_USD, cachedInput * EUR_PER_USD, output * EUR_PER_USD)

val prices: Map<String, Price> = mapOf(
    "gemini-3.5-flash-lite" to fromUsd(input = 0.30, cachedInput = 0.03, output = 2.50),
    // The judge. Its introductory price ends on 31 December 2026, so this is the price from January.
    "gemini-3.6-flash" to fromUsd(input = 1.50, cachedInput = 0.15, output = 7.50),
)

/** [output] already includes thinking tokens. Cached input is billed at its own, lower price. */
fun costOf(feature: Feature, model: String, input: Int, cached: Int, output: Int, table: Map<String, Price> = prices): CallCost {
    val p = table[model] ?: error("Add a price for $model")
    val eur = ((input - cached) * p.input + cached * p.cachedInput + output * p.output) / 1_000_000
    return CallCost(feature, model, input, cached, output, eur)
}
