package com.vysio.data.index

import kotlinx.coroutines.flow.Flow

/** Indexes notes in the background, so it finishes even if the app is closed. */
interface IndexScheduler {
    /** Queue a catch-up run. Safe to call often: runs are queued one after another, never side by side. */
    fun indexSoon()

    /** True while a run is queued or running. */
    fun indexing(): Flow<Boolean>
}
