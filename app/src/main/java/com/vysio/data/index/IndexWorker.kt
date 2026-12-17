package com.vysio.data.index

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.repository.NoteIndexRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Hilt hands the worker the app's one index, even when no screen is open. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface IndexWorkerEntryPoint {
    fun noteIndex(): NoteIndexRepository
}

class IndexWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val index = EntryPointAccessors.fromApplication(applicationContext, IndexWorkerEntryPoint::class.java).noteIndex()
        return when (index.catchUp()) {
            is EmbeddingOutcome.Done, is EmbeddingOutcome.ModelMissing -> Result.success() // no model: nothing to do yet
            is EmbeddingOutcome.Failed -> Result.failure()
        }
    }
}
