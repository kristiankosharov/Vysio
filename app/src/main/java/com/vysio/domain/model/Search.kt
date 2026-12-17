package com.vysio.domain.model

import com.vysio.data.model.Note
import com.vysio.data.model.Probe

/** Words: exact words only. Meaning: the vectors only. Both: the two lists fused. */
enum class SearchMode(val label: String) { WORDS("Words"), MEANING("Meaning"), BOTH("Both") }

/** One stored piece of a note, scored both ways: meaning (dot product) and how many query words it holds. */
data class Hit(val noteId: Long, val text: String, val cosine: Float, val words: Int)

/** A note found by a search, with its best matching piece. */
data class SearchResult(val note: Note, val hit: Hit)

/** One search mode over all the test questions. */
data class ModeReport(val mode: SearchMode, val recallAt5: Float, val msPerSearch: Float)

/** One test question: which modes found its note in the top 5, and the titles each mode put there. */
data class ProbeCheck(
    val probe: Probe,
    val expectedTitle: String?, // null if the note is gone
    val found: Map<SearchMode, Boolean>,
    val top: Map<SearchMode, List<String>>,
) {
    val failed: Boolean get() = found.values.any { !it }
}

data class SearchTestReport(val modes: List<ModeReport>, val checks: List<ProbeCheck>) {
    val failed: List<ProbeCheck> get() = checks.filter { it.failed }
}
