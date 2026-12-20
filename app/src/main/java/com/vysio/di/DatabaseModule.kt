package com.vysio.di

import android.content.Context
import com.vysio.data.local.NoteDao
import com.vysio.data.local.NotesDb
import com.vysio.data.local.ProbeDao
import com.vysio.data.local.TaskDao
import com.vysio.data.local.TasksDb
import com.vysio.data.local.openTasksDb
import com.vysio.data.local.openNotesDb
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun notesDb(@ApplicationContext context: Context): NotesDb = openNotesDb(context)

    @Provides
    fun noteDao(db: NotesDb): NoteDao = db.notes()

    @Provides
    fun probeDao(db: NotesDb): ProbeDao = db.probes()

    @Provides @Singleton
    fun tasksDb(@ApplicationContext context: Context): TasksDb = openTasksDb(context)

    @Provides
    fun taskDao(db: TasksDb): TaskDao = db.tasks()
}
