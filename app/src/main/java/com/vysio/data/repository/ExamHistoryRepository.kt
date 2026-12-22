package com.vysio.data.repository

import com.vysio.data.model.ExamRun

/** Every exam run, oldest first, so a run can be compared with the one before it. */
interface ExamHistoryRepository {
    suspend fun save(run: ExamRun)
    suspend fun runs(): List<ExamRun>

    /** Questions the last saved run passed. Empty before the first run. */
    suspend fun lastPassed(): Set<String> = runs().lastOrNull()?.passed?.toSet().orEmpty()
}
