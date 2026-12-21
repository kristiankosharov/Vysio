package com.vysio.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.vysio.data.index.WorkManagerIndexScheduler
import com.vysio.data.model.EMBEDDING_MODEL
import com.vysio.data.model.ModelSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Where the model goes: the folder ModelFileEmbedderProvider looks in, the same one `adb push` uses.
 * Null while shared storage isn't available.
 */
fun modelFile(context: Context, model: ModelSpec): File? = context.getExternalFilesDir(null)?.let { File(it, model.fileName) }

/**
 * Downloads [EMBEDDING_MODEL] into `<name>.part`, resuming from the bytes already there, then checks its SHA-256
 * and renames it only if the hash matches. The `.part` name keeps the embedder from loading a half file.
 * Network errors retry (up to 5 runs); a wrong hash fails for good.
 */
class ModelDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val model: ModelSpec = EMBEDDING_MODEL

    override suspend fun doWork(): Result {
        val target = modelFile(applicationContext, model)
            ?: return if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else fail("The phone's storage isn't available.")
        if (target.exists()) return Result.success()
        val part = File(target.parentFile, target.name + ".part")
        val needed = model.sizeBytes - part.length() + SPARE_BYTES
        if (target.parentFile!!.usableSpace < needed) return fail("Not enough space: free ${needed / 1_000_000} MB")
        showProgress(part.length())
        return try {
            download(part)
            setProgress(workDataOf(KEY_STAGE to STAGE_CHECKING))
            if (sha256(part) != model.sha256) {
                part.delete() // downloading the same wrong file again won't fix it
                return fail("The file was damaged. Try again.")
            }
            if (!part.renameTo(target)) throw IOException("Rename failed")
            // Index the notes that were saved while the model was missing.
            WorkManagerIndexScheduler(applicationContext).indexSoon()
            Result.success()
        } catch (e: IOException) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else fail("Network problem: ${e.message}")
        }
    }

    private fun fail(reason: String) = Result.failure(workDataOf(KEY_ERROR to reason))

    private suspend fun download(part: File) = withContext(Dispatchers.IO) {
        val have = part.length()
        if (have >= model.sizeBytes) return@withContext // already complete: just check it
        val conn = (URL(model.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            if (have > 0) setRequestProperty("Range", "bytes=$have-")
        }
        try {
            val append = when (conn.responseCode) {
                206 -> true // resuming
                200 -> false // the server ignored Range: start again
                else -> throw IOException("HTTP ${conn.responseCode}")
            }
            var done = if (append) have else 0L
            var reported = done
            conn.inputStream.use { input ->
                FileOutputStream(part, append).use { out ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        ensureActive() // lost network or Cancel: stop here, the .part stays for the next run
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (done - reported >= REPORT_EVERY_BYTES) {
                            reported = done
                            setProgress(workDataOf(KEY_DONE to done))
                            showProgress(done)
                        }
                    }
                }
            }
            if (done != model.sizeBytes) throw IOException("Got $done of ${model.sizeBytes} bytes")
        } finally {
            conn.disconnect()
        }
    }

    // Android 12+ can refuse a foreground service while the app is in the background; the download still runs.
    private suspend fun showProgress(done: Long) {
        try {
            setForeground(foregroundInfo(done))
        } catch (e: IllegalStateException) {
            // No notification this time; the next update tries again.
        }
    }

    private fun foregroundInfo(done: Long): ForegroundInfo {
        val ctx = applicationContext
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Model download", NotificationManager.IMPORTANCE_LOW),
        )
        val notification = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading ${model.name}")
            .setContentText("${done / 1_000_000} of ${model.sizeMb} MB")
            .setProgress(100, (done * 100 / model.sizeBytes).toInt(), false)
            .setOngoing(true)
            .addAction(0, "Cancel", WorkManager.getInstance(ctx).createCancelPendingIntent(id))
            .build()
        // minSdk is 28: the type exists from 29 and must match the manifest's dataSync.
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_DONE = "done"
        const val KEY_STAGE = "stage"
        const val KEY_ERROR = "error"
        const val STAGE_CHECKING = "checking"
        private const val CHANNEL_ID = "model"
        private const val NOTIFICATION_ID = 42
        private const val MAX_ATTEMPTS = 5
        private const val SPARE_BYTES = 100_000_000L
        private const val REPORT_EVERY_BYTES = 4_000_000L
    }
}

/** The file's SHA-256 as 64 lowercase hex characters. */
suspend fun sha256(file: File): String = withContext(Dispatchers.IO) {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1024 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}
