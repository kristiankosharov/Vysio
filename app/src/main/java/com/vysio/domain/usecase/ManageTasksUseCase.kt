package com.vysio.domain.usecase

import com.vysio.data.model.Task
import com.vysio.data.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** The to-do list the assistant fills: watch it, tick things off, delete them. */
class ManageTasksUseCase @Inject constructor(private val tasks: TaskRepository) {
    fun observe(): Flow<List<Task>> = tasks.observeAll()
    suspend fun setDone(id: Long, done: Boolean) = tasks.setDone(id, done)
    suspend fun delete(id: Long) = tasks.delete(id)
}
