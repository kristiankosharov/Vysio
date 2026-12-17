package com.vysio.data.repository

import com.vysio.data.local.ProbeDao
import com.vysio.data.local.ProbeEntity
import com.vysio.data.model.Probe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ProbeRepositoryImpl @Inject constructor(private val dao: ProbeDao) : ProbeRepository {
    override fun observeAll(): Flow<List<Probe>> = dao.all().map { rows -> rows.map { it.toProbe() } }
    override suspend fun getAll(): List<Probe> = dao.list().map { it.toProbe() }
    override suspend fun add(question: String, noteId: Long): Long = dao.insert(ProbeEntity(question = question.trim(), noteId = noteId))
    override suspend fun delete(id: Long) = dao.delete(id)

    private fun ProbeEntity.toProbe() = Probe(id, question, noteId)
}
