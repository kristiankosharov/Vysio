package com.vysio.data.repository

import com.vysio.data.model.Probe
import kotlinx.coroutines.flow.Flow

/** The search test questions. */
interface ProbeRepository {
    fun observeAll(): Flow<List<Probe>> // oldest first
    suspend fun getAll(): List<Probe>
    suspend fun add(question: String, noteId: Long): Long
    suspend fun delete(id: Long)
}
