package com.vysio.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert suspend fun insert(note: NoteEntity): Long
    @Query("SELECT * FROM notes ORDER BY createdAt DESC") fun all(): Flow<List<NoteEntity>>
    @Query("SELECT * FROM notes") suspend fun list(): List<NoteEntity>
    @Query("SELECT * FROM notes WHERE id = :id") suspend fun byId(id: Long): NoteEntity?
    @Query("SELECT id FROM notes WHERE demo = 1") suspend fun demoIds(): List<Long>
    @Query("DELETE FROM notes WHERE demo = 1") suspend fun deleteDemo()
}
