package com.vysio.data.repository

import androidx.core.net.toUri
import com.vysio.data.ai.PhotoSizeExperiment
import com.vysio.data.model.SizeExperimentOutcome
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class ExperimentRepositoryImpl @Inject constructor(
    private val experiment: PhotoSizeExperiment,
) : ExperimentRepository {

    override suspend fun compareSizes(uri: String): SizeExperimentOutcome = try {
        SizeExperimentOutcome.Done(experiment.compareSizes(uri.toUri()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        SizeExperimentOutcome.Failed(e.toPhotoError())
    }
}
