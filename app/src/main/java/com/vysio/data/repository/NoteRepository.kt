package com.vysio.data.repository

import com.vysio.data.model.Note
import kotlinx.coroutines.flow.Flow

/** The one notes table. Every later feature reads through this. */
interface NoteRepository {
    fun observeAll(): Flow<List<Note>>      // newest first
    suspend fun getAll(): List<Note>
    suspend fun getById(id: Long): Note?
    suspend fun insert(note: Note): Long

    /** Removes only the notes demo mode added, and returns their ids so their search pieces can go too. */
    suspend fun deleteDemo(): List<Long> = emptyList()
}
