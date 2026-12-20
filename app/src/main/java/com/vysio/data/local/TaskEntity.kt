package com.vysio.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vysio.data.model.Task
import java.time.LocalDate

/** The unique title stops the same task being added twice, even if the model asks twice. */
@Entity(tableName = "tasks", indices = [Index("title", unique = true)])
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val due: String?, // YYYY-MM-DD, so it sorts as text
    val done: Boolean = false,
)

fun TaskEntity.toTask() = Task(id, title, due?.let(LocalDate::parse), done)
fun Task.toEntity() = TaskEntity(id, title, due?.toString(), done)
