package com.vysio.domain.model

import com.vysio.data.model.Note

/**
 * Similar notes scoring below this are hidden. Set it from the Meaning lab: midway between the
 * lowest "same" score and the highest "different" one.
 */
const val SIMILAR_LIMIT = 0.50f

data class SimilarNote(val note: Note, val score: Float)

data class TestPair(val a: String, val b: String, val same: Boolean)

data class ScoredPair(val a: String, val b: String, val same: Boolean, val score: Float)

/** Pairs with a known answer. Two mix Hindi and English, typed in English letters: a hard test. */
val testPairs = listOf(
    TestPair("Dentist at 5 on Friday", "Doctor visit this week", true),
    TestPair("Electricity bill due on the 18th", "Pay for the power before Friday", true),
    TestPair("Buy milk and eggs", "Grocery list", true),
    TestPair("Mummy ki dawai laani hai", "Buy Mom's medicine", true),
    TestPair("Dentist at 5 on Friday", "Grocery list", false),
    TestPair("Electricity bill due on the 18th", "Riya's wedding is on Friday", false),
    TestPair("Buy milk and eggs", "Fix the login crash", false),
    TestPair("Mummy ki dawai laani hai", "Electricity bill due on the 18th", false),
)

/**
 * Good news is a clear gap: the lowest "same" score above the highest "different" one.
 * The limit goes in the middle.
 */
data class Separation(val lowestSame: Float?, val highestDifferent: Float?) {
    val gap: Float? = if (lowestSame != null && highestDifferent != null) lowestSame - highestDifferent else null
    val suggestedLimit: Float? = if (gap != null && gap > 0f) (lowestSame!! + highestDifferent!!) / 2f else null

    companion object {
        fun of(pairs: List<ScoredPair>) = Separation(
            lowestSame = pairs.filter { it.same }.minOfOrNull { it.score },
            highestDifferent = pairs.filterNot { it.same }.maxOfOrNull { it.score },
        )
    }
}
