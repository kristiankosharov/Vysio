package com.vysio.domain.usecase

import com.vysio.data.model.SizeExperimentOutcome
import com.vysio.data.repository.ExperimentRepository
import javax.inject.Inject

class RunSizeExperimentUseCase @Inject constructor(private val experiments: ExperimentRepository) {
    suspend operator fun invoke(uri: String): SizeExperimentOutcome = experiments.compareSizes(uri)
}
