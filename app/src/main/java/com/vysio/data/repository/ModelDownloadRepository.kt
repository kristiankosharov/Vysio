package com.vysio.data.repository

import com.vysio.data.model.ModelState
import kotlinx.coroutines.flow.Flow

/** Downloads the meaning model in the background; it survives the app closing and resumes after a lost connection. */
interface ModelDownloadRepository {
    /** The download state, updated as it changes. Ready as soon as the checked file exists. */
    fun state(): Flow<ModelState>

    /** Starts the download. A second call while one exists does nothing. */
    fun start()

    /** Stops the download; the bytes so far stay, so the next start resumes. */
    fun cancel()
}
