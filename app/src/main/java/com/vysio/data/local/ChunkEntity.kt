package com.vysio.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One piece of a note and its vector. The vector is only valid for the model named in [modelId]. */
@Entity(tableName = "chunks", indices = [Index("noteId")])
class ChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val text: String,
    val vector: ByteArray,
    val modelId: String,
)
