package com.vysio.data.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.vysio.data.download.ModelDownloadWorker
import com.vysio.data.download.modelFile
import com.vysio.data.model.EMBEDDING_MODEL
import com.vysio.data.model.ModelSpec
import com.vysio.data.model.ModelState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** Runs [ModelDownloadWorker] as unique work, so the model never downloads twice at once. */
class WorkManagerModelDownloadRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : ModelDownloadRepository {

    private val model = EMBEDDING_MODEL
    private val workManager get() = WorkManager.getInstance(context)

    override fun state(): Flow<ModelState> =
        workManager.getWorkInfosForUniqueWorkFlow(model.workName)
            .map { infos -> toModelState(model, fileExists = modelFile(context, model)?.exists() == true, info = infos.firstOrNull()) }
            .distinctUntilChanged()

    override fun start() {
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresStorageNotLow(true)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // KEEP ignores a second tap while a download exists; a finished (failed) one is replaced anyway.
        workManager.enqueueUniqueWork(model.workName, ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel() {
        workManager.cancelUniqueWork(model.workName)
    }
}

/** Maps WorkManager's state onto the card's. The checked file wins: once it exists the model is Ready. */
internal fun toModelState(model: ModelSpec, fileExists: Boolean, info: WorkInfo?): ModelState = when {
    fileExists -> ModelState.Ready
    info == null -> ModelState.NotDownloaded
    info.state == WorkInfo.State.ENQUEUED || info.state == WorkInfo.State.BLOCKED -> ModelState.Waiting
    info.state == WorkInfo.State.RUNNING ->
        if (info.progress.getString(ModelDownloadWorker.KEY_STAGE) == ModelDownloadWorker.STAGE_CHECKING) {
            ModelState.Checking
        } else {
            ModelState.Downloading(
                doneMb = info.progress.getLong(ModelDownloadWorker.KEY_DONE, 0) / 1_000_000,
                totalMb = model.sizeMb,
            )
        }
    info.state == WorkInfo.State.FAILED ->
        ModelState.Failed(info.outputData.getString(ModelDownloadWorker.KEY_ERROR) ?: "Unknown error")
    else -> ModelState.NotDownloaded // cancelled, or succeeded but the file was deleted since
}
