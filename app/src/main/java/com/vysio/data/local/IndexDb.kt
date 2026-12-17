package com.vysio.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Its own file: the index is a copy that can always be rebuilt from the notes, so it can be thrown away. */
@Database(entities = [ChunkEntity::class], version = 1, exportSchema = false)
abstract class IndexDb : RoomDatabase() {
    abstract fun chunks(): ChunkDao
}

fun openIndexDb(context: Context) =
    Room.databaseBuilder(context, IndexDb::class.java, "index.db")
        .fallbackToDestructiveMigration(dropAllTables = true) // only a copy: rebuild it instead of migrating
        .build()
