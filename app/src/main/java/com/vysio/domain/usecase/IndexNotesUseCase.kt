package com.vysio.domain.usecase

import com.vysio.data.index.IndexScheduler
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Indexes new notes in the background, and says while it is doing so. */
class IndexNotesUseCase @Inject constructor(private val scheduler: IndexScheduler) {
    fun soon() = scheduler.indexSoon()
    fun running(): Flow<Boolean> = scheduler.indexing()
}
