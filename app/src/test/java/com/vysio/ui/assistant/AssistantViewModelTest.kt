package com.vysio.ui.assistant

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.AnswerError
import com.vysio.data.model.ModelTurn
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolResult
import com.vysio.data.model.ToolSpec
import com.vysio.data.repository.AssistantChat
import com.vysio.data.repository.AssistantRepository
import com.vysio.domain.model.ToolRun
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.ToolRunner
import com.vysio.domain.usecase.AskAssistantUseCase
import com.vysio.testing.FakeReminderScheduler
import com.vysio.ui.components.Approval
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.args
import com.vysio.testing.fixedClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantViewModelTest {

    /** The model: asks for createTask when the message says "task", setReminder for "remind", else just talks. */
    private inner class FakeAssistant : AssistantRepository {
        var failFirst: AnswerError? = null
        var hold: CompletableDeferred<Unit>? = null
        var opened = 0
        override fun openChat(tools: List<ToolSpec>, extraRules: String): AssistantChat {
            opened++
            return object : AssistantChat {
                override suspend fun send(message: String): ModelTurn {
                    hold?.await()
                    failFirst?.let { failFirst = null; return ModelTurn.Failed(it) }
                    return when {
                        "task" in message -> ModelTurn.Calls(listOf(ToolCall("createTask", args("title" to "Call the plumber"), "1")))
                        "remind" in message.lowercase() -> ModelTurn.Calls(listOf(ToolCall("setReminder", args("message" to "Pay rent", "when" to "2026-12-21T09:00"), "1")))
                        else -> ModelTurn.Text("Hello!")
                    }
                }
                override suspend fun sendResults(results: List<ToolResult>): ModelTurn =
                    ModelTurn.Text(if ("error" in results.single().response) "OK, I didn't." else "Done.")
            }
        }
        override fun openBrain(tools: List<ToolSpec>, extraRules: String) = error("Ask doesn't use the agent")
    }

    private val assistant = FakeAssistant()
    private val tasks = FakeTaskRepository()
    private val reminders = FakeReminderScheduler()

    private fun TransformTestScope.newViewModel() = AssistantViewModel(
        AskAssistantUseCase(assistant),
        listOf(CreateTaskTool(tasks), SetReminderTool(reminders, fixedClock)),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    private val created = ToolRun("createTask", buildJsonObject { put("status", "created") })

    @Test fun aWriteToolWaitsForAllowThenTheChatShowsWhatRan() = transformTest {
        val vm = newViewModel()
        vm.send("  Add a task to call the plumber ")
        settle()
        assertEquals(Approval("Add task: Call the plumber", isReminder = false), vm.state.value.approval)
        assertEquals(Working("Add a task to call the plumber"), vm.state.value.working)
        assertTrue(tasks.saved.value.isEmpty()) // nothing changes before Allow

        vm.send("Another message while busy") // ignored
        vm.answer(true)
        settle()
        val state = vm.state.value
        assertNull(state.approval)
        assertNull(state.working)
        assertEquals(
            listOf(ChatItem.User(0, "Add a task to call the plumber"), ChatItem.Ran(1, created), ChatItem.Reply(2, "Done.")),
            state.items,
        )
        assertEquals("Call the plumber", tasks.saved.value.single().title)
        assertEquals(1, assistant.opened)
    }

    @Test fun dontAllowMeansNothingChanges() = transformTest {
        val vm = newViewModel()
        vm.send("Remind me to pay the rent tomorrow at 9")
        settle()
        assertEquals(Approval("Remind you: Pay rent, at 2026-12-21 09:00", isReminder = true), vm.state.value.approval)

        vm.answer(false)
        settle()
        assertTrue(reminders.scheduled.isEmpty())
        val ran = vm.state.value.items.filterIsInstance<ChatItem.Ran>().single().run
        assertEquals(ToolRunner.DECLINED, (ran.result["error"] as kotlinx.serialization.json.JsonPrimitive).content)
        assertEquals("OK, I didn't.", (vm.state.value.items.last() as ChatItem.Reply).text)
    }

    @Test fun answeringWithNothingWaitingDoesNothing() = transformTest {
        val vm = newViewModel()
        vm.answer(true)
        vm.send("   ")
        vm.send("hi")
        settle()
        assertEquals(listOf(ChatItem.User(0, "hi"), ChatItem.Reply(1, "Hello!")), vm.state.value.items)
    }

    @Test fun aLostConnectionKeepsTheMessageForTryAgain() = transformTest {
        val vm = newViewModel()
        assistant.failFirst = AnswerError.OFFLINE
        vm.send("hi")
        settle()
        assertEquals(FailedSend("hi", emptyList(), AnswerError.OFFLINE), vm.state.value.failed)
        assertTrue(vm.state.value.items.isEmpty())

        vm.retry()
        settle()
        assertNull(vm.state.value.failed)
        assertEquals("Hello!", (vm.state.value.items.last() as ChatItem.Reply).text)
        vm.retry() // nothing failed: nothing to do
        settle()
        assertEquals(2, assistant.opened)
    }

    @Test fun showsTheMessageWhileWorking() = transformTest {
        val vm = newViewModel()
        assistant.hold = CompletableDeferred()
        vm.send("hi")
        settle()
        assertEquals(Working("hi"), vm.state.value.working)
        assistant.hold!!.complete(Unit)
        settle()
        assertNull(vm.state.value.working)
    }

    @Test fun theNextMessageContinuesTheChatUntilSomethingFails() = transformTest {
        val vm = newViewModel()
        vm.send("hi")
        settle()
        vm.send("hi again")
        settle()
        assertEquals(1, assistant.opened) // one conversation for both

        assistant.failFirst = AnswerError.OFFLINE
        vm.send("hi")
        settle()
        vm.retry()
        settle()
        assertEquals(2, assistant.opened) // a fresh one after the failure
    }

    @Test fun explainsWhenNotificationsAreOff() = transformTest {
        val vm = newViewModel()
        vm.notificationsOff()
        settle()
        assertEquals(listOf(ChatItem.Notice(0, NOTIFICATIONS_OFF)), vm.state.value.items)
    }
}
