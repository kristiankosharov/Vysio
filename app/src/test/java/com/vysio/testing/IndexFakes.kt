package com.vysio.testing

import com.vysio.data.local.ChunkDao
import com.vysio.data.local.ChunkEntity
import com.vysio.data.local.ProbeDao
import com.vysio.data.local.ProbeEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeChunkDao : ChunkDao {
    val rows = mutableListOf<ChunkEntity>()
    private var nextId = 1L
    override suspend fun insert(chunks: List<ChunkEntity>) {
        chunks.forEach { rows += ChunkEntity(nextId++, it.noteId, it.text, it.vector, it.modelId) }
    }
    override suspend fun deleteNote(noteId: Long) { rows.removeAll { it.noteId == noteId } }
    override suspend fun deleteOtherModels(modelId: String) { rows.removeAll { it.modelId != modelId } }
    override suspend fun indexedNotes() = rows.map { it.noteId }.distinct()
    override suspend fun forModel(modelId: String) = rows.filter { it.modelId == modelId }
}

class FakeProbeDao : ProbeDao {
    val rows = MutableStateFlow(emptyList<ProbeEntity>())
    private var nextId = 1L
    override suspend fun insert(probe: ProbeEntity): Long =
        nextId++.also { rows.value = rows.value + probe.copy(id = it) }
    override suspend fun delete(id: Long) { rows.value = rows.value.filterNot { it.id == id } }
    override fun all(): Flow<List<ProbeEntity>> = rows
    override suspend fun list() = rows.value
}
