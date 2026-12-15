package com.vysio.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [NoteEntity::class], version = 1, exportSchema = false)
abstract class NotesDb : RoomDatabase() {
    abstract fun notes(): NoteDao
}

/** Called once, by DatabaseModule. */
fun openNotesDb(context: Context) =
    Room.databaseBuilder(context, NotesDb::class.java, "notes.db").build()
