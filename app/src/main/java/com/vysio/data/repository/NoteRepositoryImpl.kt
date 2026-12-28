package com.vysio.data.repository

import com.vysio.data.local.NoteDao
import com.vysio.data.mapper.toDomain
import com.vysio.data.mapper.toEntity
import com.vysio.data.model.Note
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class NoteRepositoryImpl @Inject constructor(private val dao: NoteDao) : NoteRepository {
    override fun observeAll(): Flow<List<Note>> = dao.all().map { rows -> rows.map { it.toDomain() } }
    override suspend fun getAll(): List<Note> = dao.list().map { it.toDomain() }
    override suspend fun getById(id: Long): Note? = dao.byId(id)?.toDomain()
    override suspend fun insert(note: Note): Long = dao.insert(note.toEntity())
    override suspend fun deleteDemo(): List<Long> = dao.demoIds().also { dao.deleteDemo() }
}
