package com.vysio.domain.usecase

import com.vysio.data.repository.MemoryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** What the Memory screen can do: see every fact, and forget one or all. */
class ManageMemoryUseCase @Inject constructor(private val memory: MemoryRepository) {
    fun observe(): Flow<List<String>> = memory.observe()
    fun forget(fact: String) = memory.forget(fact)
    fun forgetAll() = memory.forgetAll()
}
