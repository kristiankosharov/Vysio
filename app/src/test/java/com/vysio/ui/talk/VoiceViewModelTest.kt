package com.vysio.ui.talk

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.androidengineers.agent_quickstart_android.model.TranscriptSpeaker
import com.androidengineers.agent_quickstart_android.model.TranscriptTurn
import com.androidengineers.agent_quickstart_android.model.TranscriptTurnStatus
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.Feature
import com.vysio.data.model.ToolCall
import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.LiveVoiceRepository
import com.vysio.data.repository.VoiceConsentRepository
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ListTasksTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.usecase.AskNotesUseCase
import com.vysio.testing.FakeReminderScheduler
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.args
import com.vysio.testing.fixedClock
import com.vysio.ui.components.Approval
import com.vysio.ui.conversation.Happened
import com.vysio.ui.conversation.LiveLine
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceViewModelTest {
    private val tasks = FakeTaskRepository()
    private val reminders = FakeReminderScheduler()
    private val unused = object : AnswerRepository { override suspend fun answer(prompt: String, feature: Feature): AnswerReply = error("not asked") }
    private val consents = object : VoiceConsentRepository {
        var saved: Boolean? = null
        override fun answer() = saved
        override fun save(answer: Boolean?) { saved = answer }
    }

    private val liveVoice = object : LiveVoiceRepository {
        override var configured = true
        var up = true
        var asked = 0
        override suspend fun reachable(): Boolean { asked++; return up }
    }

    private fun TransformTestScope.newViewModel(bridge: ((VoiceViewModel) -> (suspend (String) -> Unit))? = null) = VoiceViewModel(
        SearchNotesTool(AskNotesUseCase(mockk(), unused)), ListTasksTool(tasks), CreateTaskTool(tasks),
        SetReminderTool(reminders, fixedClock), consents, liveVoice,
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
        bridge = bridge,
    )

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }
    private val addPlumber = ToolCall("createTask", args("title" to "Call the plumber", "due" to ""), "t")

    @Test fun theNoticeIsShownUntilAnsweredAndTheAnswerIsKept() = transformTest {
        val vm = newViewModel()
        settle()
        assertNull(vm.state.value.consent)
        vm.consent(true)
        settle()
        assertEquals(true, vm.state.value.consent)
        assertEquals(true, consents.saved)
        assertEquals(true, newViewModel().also { settle() }.state.value.consent) // next start: no notice
        vm.consent(false)
        vm.askAgain()
        settle()
        assertNull(vm.state.value.consent)
        assertNull(consents.saved)
    }

    @Test fun theCloudAgentsCallWaitsForAllow() = transformTest {
        val vm = newViewModel()
        val result = backgroundScope.async { vm.runner.run(addPlumber) }
        settle()
        assertEquals(Approval("Add task: Call the plumber", isReminder = false), vm.state.value.approval)
        assertTrue(tasks.saved.value.isEmpty())
        vm.answer(true)
        settle()
        assertFalse("error" in result.await())
        assertEquals(1, tasks.saved.value.size)
        assertNull(vm.state.value.approval)
    }

    @Test fun dontAllowTellsTheAgentNo() = transformTest {
        val vm = newViewModel()
        val result = backgroundScope.async { vm.runner.run(ToolCall("setReminder", args("message" to "Pay rent", "when" to "2026-12-22T09:00"), "r")) }
        settle()
        assertTrue(vm.state.value.approval!!.isReminder)
        vm.answer(false)
        settle()
        assertTrue("error" in result.await())
        assertTrue(reminders.scheduled.isEmpty())
    }

    @Test fun everyCallThatRanIsListed() = transformTest {
        val vm = newViewModel()
        vm.ran(ToolCall("listTasks", emptyMap(), "l"), buildJsonObject { put("tasks", kotlinx.serialization.json.JsonArray(emptyList())) })
        vm.ran(addPlumber, buildJsonObject { put("error", "The user didn't answer in time. Nothing was changed.") })
        settle()
        assertEquals(
            listOf(
                Happened("Checked your tasks"),
                Happened("Didn't add the task: Call the plumber. The user didn't answer in time. Nothing was changed.", failed = true),
            ),
            vm.state.value.happened,
        )
        vm.answer(true) // nothing waiting: nothing happens
    }

    @Test fun theNextSessionStartsClean() = transformTest {
        val vm = newViewModel()
        vm.ran(ToolCall("searchNotes", args("query" to "due"), "s"), buildJsonObject { put("results", kotlinx.serialization.json.JsonArray(emptyList())) })
        settle()
        assertEquals(listOf(Happened("Searched notes")), vm.state.value.happened)
        vm.sessionEnded()
        settle()
        assertTrue(vm.state.value.happened.isEmpty())
    }

    @Test fun agorasTranscriptBecomesChatLines() {
        fun turn(key: String, user: Boolean, text: String, status: TranscriptTurnStatus = TranscriptTurnStatus.END) =
            TranscriptTurn(key, 0, null, if (user) TranscriptSpeaker.USER else TranscriptSpeaker.AGENT, text, status, 0)
        val history = listOf(turn("1", true, " What's due? "), turn("2", false, "Rent, on Friday."), turn("3", true, "  "))
        assertEquals(
            listOf(LiveLine(true, "What's due?"), LiveLine(false, "Rent, on Friday."), LiveLine(true, "And the", final = false)),
            liveLines(history, turn("4", true, "And the", TranscriptTurnStatus.IN_PROGRESS)),
        )
        assertEquals(2, liveLines(history, history[1]).size) // already in the history: not twice
        assertTrue(liveLines(emptyList(), null).isEmpty())
    }

    @Test fun theMicrophoneTriesAgoraFirstAndFallsBackToGoogle() = transformTest {
        val vm = newViewModel()
        assertEquals(MicChoice.ASK_FIRST, vm.choose()) // not answered yet: the notice
        vm.consent(true)
        assertEquals(MicChoice.LIVE, vm.choose())
        liveVoice.up = false
        assertEquals(MicChoice.GOOGLE_SERVER_DOWN, vm.choose()) // the server or tunnel is down
        assertEquals(3, liveVoice.asked)

        vm.consent(false)
        assertEquals(MicChoice.GOOGLE, vm.choose()) // a Cancel: nothing goes to Agora, not even a health check
        liveVoice.configured = false
        vm.askAgain()
        assertEquals(MicChoice.GOOGLE, vm.choose()) // no server address in this build
        assertEquals(3, liveVoice.asked)
    }

    @Test fun onlyTheFourDay19ToolsAreOffered() = transformTest {
        assertEquals(listOf("searchNotes", "listTasks", "createTask", "setReminder"), newViewModel().runner.tools.map { it.name })
    }

    @Test fun theBridgeBelongsToTheSessionNotTheScreen() = transformTest {
        val events = mutableListOf<String>()
        val vm = newViewModel { model ->
            { channel ->
                events += "open $channel"
                try {
                    model.runner.run(ToolCall("createTask", args("title" to "Pay rent"), "1"))
                    awaitCancellation()
                } finally { events += "close $channel" }
            }
        }
        vm.serve("a")
        settle()
        vm.serve("a") // the screen after a rotation: same session, same call, same card
        settle()
        assertEquals(listOf("open a"), events)
        vm.answer(true)
        settle()
        assertEquals("Pay rent", tasks.saved.value.single().title)

        vm.serve("b") // a new session
        settle()
        assertEquals(listOf("open a", "close a", "open b"), events)
        assertTrue(vm.state.value.approval != null)
        vm.sessionEnded()
        settle()
        assertEquals("close b", events.last())
        assertNull(vm.state.value.approval) // no card is left from a session that's over
    }
}
