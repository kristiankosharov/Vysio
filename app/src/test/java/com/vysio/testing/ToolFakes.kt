package com.vysio.testing

import com.vysio.data.local.TaskDao
import com.vysio.data.local.TaskEntity
import com.vysio.data.model.Task
import com.vysio.data.reminder.ReminderScheduler
import com.vysio.data.repository.MemoryRepository
import com.vysio.data.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonPrimitive
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** 2026-12-20 at 08:00, every time. */
val fixedClock: Clock = Clock.fixed(Instant.parse("2026-12-20T08:00:00Z"), ZoneOffset.UTC)

fun args(vararg pairs: Pair<String, String>) = pairs.associate { (k, v) -> k to JsonPrimitive(v) }

/** Like Room with the unique title index: a second task with the same title is ignored. */
class FakeTaskRepository(tasks: List<Task> = emptyList()) : TaskRepository {
    val saved = MutableStateFlow(tasks)
    override suspend fun add(title: String, due: LocalDate?): Boolean {
        if (saved.value.any { it.title == title }) return false
        saved.value = saved.value + Task(id = (saved.value.maxOfOrNull { it.id } ?: 0) + 1, title = title, due = due)
        return true
    }
    override fun observeAll(): Flow<List<Task>> = saved
    override suspend fun open(): List<Task> = saved.value.filter { !it.done }.sortedWith(compareBy(nullsLast()) { it.due })
    override suspend fun setDone(id: Long, done: Boolean) {
        saved.value = saved.value.map { if (it.id == id) it.copy(done = done) else it }
    }
    override suspend fun delete(id: Long) { saved.value = saved.value.filterNot { it.id == id } }
}

class FakeTaskDao : TaskDao {
    val rows = MutableStateFlow(emptyList<TaskEntity>())
    override suspend fun insert(task: TaskEntity): Long {
        if (rows.value.any { it.title == task.title }) return -1
        val id = rows.value.size + 1L
        rows.value = rows.value + task.copy(id = id)
        return id
    }
    override fun all(): Flow<List<TaskEntity>> = rows
    override suspend fun open(): List<TaskEntity> = rows.value.filter { !it.done }.sortedWith(compareBy(nullsLast()) { it.due })
    override suspend fun setDone(id: Long, done: Boolean) {
        rows.value = rows.value.map { if (it.id == id) it.copy(done = done) else it }
    }
    override suspend fun delete(id: Long) { rows.value = rows.value.filterNot { it.id == id } }
}

/** Like the SharedPreferences store: the newest [MemoryRepository.MAX_FACTS] facts, newest last. */
class FakeMemory(vararg facts: String) : MemoryRepository {
    val saved = MutableStateFlow(facts.toList())
    override fun facts() = saved.value
    override fun observe(): Flow<List<String>> = saved
    override fun add(fact: String) { saved.value = (saved.value - fact + fact).takeLast(MemoryRepository.MAX_FACTS) }
    override fun forget(fact: String) { saved.value = saved.value - fact }
    override fun forgetAll() { saved.value = emptyList() }
}

class FakeReminderScheduler : ReminderScheduler {
    data class Scheduled(val message: String, val at: LocalDateTime, val after: Duration)
    val scheduled = mutableListOf<Scheduled>()
    override fun schedule(message: String, at: LocalDateTime, after: Duration) { scheduled += Scheduled(message, at, after) }
}
