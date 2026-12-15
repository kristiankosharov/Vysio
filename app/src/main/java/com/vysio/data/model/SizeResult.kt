package com.vysio.data.model

/** One run of the photo-size experiment: the photo shrunk to [maxSide] px, then read by Gemini. */
data class SizeResult(val maxSide: Int, val kb: Int, val imageTokens: Int?, val ms: Long, val json: String)

/** Like PhotoReading: a failure is a value, so no Firebase exception leaves the data layer. */
sealed interface SizeExperimentOutcome {
    data class Done(val results: List<SizeResult>) : SizeExperimentOutcome
    data class Failed(val error: PhotoError) : SizeExperimentOutcome
}
