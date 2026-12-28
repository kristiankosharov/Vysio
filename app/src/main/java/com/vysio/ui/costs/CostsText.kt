package com.vysio.ui.costs

import java.util.Locale
import kotlin.math.roundToInt

/** Euros with enough decimals to see a single call: €12.40, €0.018, €0.00041. */
fun euros(eur: Double): String = when {
    eur >= 1 -> "€%,.2f".format(Locale.ROOT, eur)
    eur >= 0.01 -> "€%.3f".format(Locale.ROOT, eur)
    eur == 0.0 -> "€0"
    else -> "€" + "%.5f".format(Locale.ROOT, eur).trimEnd('0')
}

fun percent(share: Double): String = "${(share * 100).roundToInt()}%"

/** "38% of input came from the cache". */
fun cacheLine(rate: Double): String = "${percent(rate)} of input came from the cache"

/** "7 answers for free". */
fun freeLine(free: Int): String = if (free == 1) "1 answer for free" else "$free answers for free"

/** "1,240 in · 0 cached · 86 out". */
fun tokensLine(input: Int, cached: Int, output: Int): String =
    "%,d in · %,d cached · %,d out".format(Locale.ROOT, input, cached, output)
