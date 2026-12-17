package com.vysio.domain.usecase

import com.vysio.data.model.Probe
import com.vysio.data.repository.ProbeRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The search test questions: list, add, remove. */
class ManageProbesUseCase @Inject constructor(private val probes: ProbeRepository) {
    fun observe(): Flow<List<Probe>> = probes.observeAll()

    /** A blank question is ignored. */
    suspend fun add(question: String, noteId: Long) {
        if (question.isNotBlank()) probes.add(question, noteId)
    }

    suspend fun delete(id: Long) = probes.delete(id)
}
