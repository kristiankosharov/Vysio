package com.vysio.data.repository

import com.vysio.data.model.Task
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface TaskRepository {
    /** True if the task was added, false if one with this title is already there. */
    suspend fun add(title: String, due: LocalDate?): Boolean
    fun observeAll(): Flow<List<Task>>
    /** Not done yet, soonest first. */
    suspend fun open(): List<Task>
    suspend fun setDone(id: Long, done: Boolean)
}
