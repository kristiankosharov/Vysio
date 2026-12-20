package com.vysio.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Its own file: tasks are the assistant's, not the notes'. */
@Database(entities = [TaskEntity::class], version = 1, exportSchema = false)
abstract class TasksDb : RoomDatabase() {
    abstract fun tasks(): TaskDao
}

fun openTasksDb(context: Context) =
    Room.databaseBuilder(context, TasksDb::class.java, "tasks.db").build()
