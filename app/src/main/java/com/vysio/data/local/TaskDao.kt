package com.vysio.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    /** Returns -1 if a task with this title already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(task: TaskEntity): Long

    /** Soonest first; tasks with no due date last. */
    @Query("SELECT * FROM tasks ORDER BY due IS NULL, due")
    fun all(): Flow<List<TaskEntity>>

    @Query("UPDATE tasks SET done = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)
}
