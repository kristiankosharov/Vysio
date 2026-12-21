package com.vysio.data.repository

import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.workDataOf
import com.vysio.data.model.EMBEDDING_MODEL
import com.vysio.data.model.ModelState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.UUID

class ToModelStateTest {
    private val model = EMBEDDING_MODEL

    private fun info(state: WorkInfo.State, progress: Data = Data.EMPTY, output: Data = Data.EMPTY) =
        WorkInfo(UUID.randomUUID(), state, emptySet(), output, progress)

    @Test fun theCheckedFileWinsOverAnyWorkState() =
        assertEquals(ModelState.Ready, toModelState(model, fileExists = true, info = info(WorkInfo.State.RUNNING)))

    @Test fun noWorkAndNoFileIsNotDownloaded() =
        assertEquals(ModelState.NotDownloaded, toModelState(model, fileExists = false, info = null))

    @Test fun enqueuedAndBlockedAreWaiting() {
        assertEquals(ModelState.Waiting, toModelState(model, false, info(WorkInfo.State.ENQUEUED)))
        assertEquals(ModelState.Waiting, toModelState(model, false, info(WorkInfo.State.BLOCKED)))
    }

    @Test fun runningReportsMegabytes() {
        val state = toModelState(model, false, info(WorkInfo.State.RUNNING, progress = workDataOf("done" to 80_500_000L)))
        assertEquals(ModelState.Downloading(80, 164), state)
    }

    @Test fun runningInTheCheckingStageIsChecking() =
        assertEquals(ModelState.Checking, toModelState(model, false, info(WorkInfo.State.RUNNING, progress = workDataOf("stage" to "checking"))))

    @Test fun failedCarriesTheReason() {
        val state = toModelState(model, false, info(WorkInfo.State.FAILED, output = workDataOf("error" to "The file was damaged. Try again.")))
        assertEquals(ModelState.Failed("The file was damaged. Try again."), state)
        assertEquals(ModelState.Failed("Unknown error"), toModelState(model, false, info(WorkInfo.State.FAILED)))
    }

    @Test fun cancelledOrSucceededWithoutAFileIsNotDownloaded() {
        assertEquals(ModelState.NotDownloaded, toModelState(model, false, info(WorkInfo.State.CANCELLED)))
        assertEquals(ModelState.NotDownloaded, toModelState(model, false, info(WorkInfo.State.SUCCEEDED)))
    }
}
