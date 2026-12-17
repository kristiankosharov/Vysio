package com.vysio.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface ChunkDao {
    @Insert suspend fun insert(chunks: List<ChunkEntity>)
    @Query("DELETE FROM chunks WHERE noteId = :noteId") suspend fun deleteNote(noteId: Long)
    @Query("DELETE FROM chunks WHERE modelId != :modelId") suspend fun deleteOtherModels(modelId: String)
    @Query("SELECT DISTINCT noteId FROM chunks") suspend fun indexedNotes(): List<Long>
    @Query("SELECT * FROM chunks WHERE modelId = :modelId") suspend fun forModel(modelId: String): List<ChunkEntity>

    /** A note's new pieces replace its old ones, so an edit never leaves old text behind. */
    @Transaction
    suspend fun replace(noteId: Long, chunks: List<ChunkEntity>) {
        deleteNote(noteId)
        insert(chunks)
    }
}
