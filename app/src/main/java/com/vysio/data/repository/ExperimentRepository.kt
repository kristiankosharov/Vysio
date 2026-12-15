package com.vysio.data.repository

import com.vysio.data.model.SizeExperimentOutcome

interface ExperimentRepository {
    /** Reads the photo at [uri] at 384, 1024 and 2048 px: three Gemini calls. Nothing is saved. */
    suspend fun compareSizes(uri: String): SizeExperimentOutcome
}
