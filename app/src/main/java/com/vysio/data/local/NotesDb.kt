package com.vysio.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [NoteEntity::class, ProbeEntity::class], version = 3, exportSchema = false)
abstract class NotesDb : RoomDatabase() {
    abstract fun notes(): NoteDao
    abstract fun probes(): ProbeDao
}

/** Called once, by DatabaseModule. */
fun openNotesDb(context: Context) =
    Room.databaseBuilder(context, NotesDb::class.java, "notes.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .build()
