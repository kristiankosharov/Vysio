package com.vysio.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A test question and the note that answers it. Kept with the notes: unlike the index, it can't be rebuilt. */
@Entity(tableName = "probes")
data class ProbeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val question: String,
    val noteId: Long,
)

@Dao
interface ProbeDao {
    @Insert suspend fun insert(probe: ProbeEntity): Long
    @Query("DELETE FROM probes WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT * FROM probes ORDER BY id") fun all(): Flow<List<ProbeEntity>>
    @Query("SELECT * FROM probes ORDER BY id") suspend fun list(): List<ProbeEntity>
}
