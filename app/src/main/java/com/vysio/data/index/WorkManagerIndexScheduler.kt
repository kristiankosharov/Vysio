package com.vysio.data.index

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class WorkManagerIndexScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : IndexScheduler {

    private val work get() = WorkManager.getInstance(context)

    // APPEND_OR_REPLACE: a save during a run queues one more run after it, and a failed run is replaced.
    override fun indexSoon() {
        work.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, OneTimeWorkRequestBuilder<IndexWorker>().build())
    }

    override fun indexing(): Flow<Boolean> =
        work.getWorkInfosForUniqueWorkFlow(WORK_NAME)
            .map { infos -> infos.any { !it.state.isFinished } }
            .distinctUntilChanged()

    private companion object {
        const val WORK_NAME = "index"
    }
}
