package com.vysio.data.repository

import com.vysio.data.local.TaskDao
import com.vysio.data.local.TaskEntity
import com.vysio.data.local.toTask
import com.vysio.data.model.Task
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

class TaskRepositoryImpl @Inject constructor(private val dao: TaskDao) : TaskRepository {
    override suspend fun add(title: String, due: LocalDate?): Boolean =
        dao.insert(TaskEntity(title = title, due = due?.toString())) != -1L

    override fun observeAll(): Flow<List<Task>> = dao.all().map { list -> list.map { it.toTask() } }

    override suspend fun open(): List<Task> = dao.open().map { it.toTask() }

    override suspend fun setDone(id: Long, done: Boolean) = dao.setDone(id, done)

    override suspend fun delete(id: Long) = dao.delete(id)
}
