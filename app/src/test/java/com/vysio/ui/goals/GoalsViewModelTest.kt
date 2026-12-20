package com.vysio.ui.goals

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.AnswerError
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.BrainError
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn
import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.AssistantChat
import com.vysio.data.repository.AssistantRepository
import com.vysio.data.repository.Brain
import com.vysio.domain.agent.Step
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ListTasksTool
import com.vysio.domain.tools.RememberTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.usecase.AskNotesUseCase
import com.vysio.domain.usecase.NewAgentUseCase
import com.vysio.testing.FakeMemory
import com.vysio.testing.FakeReminderScheduler
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.args
import com.vysio.testing.fixedClock
import com.vysio.ui.components.Approval
import io.mockk.mockk
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalsViewModelTest {
    /** Each turn is a reply, or an exception to throw: a scripted brain, no network. */
    private val script = ArrayDeque<Any>()
    private var opened = 0
    private var openFails = false
    private val assistant = object : AssistantRepository {
        override fun openChat(tools: List<ToolSpec>, extraRules: String): AssistantChat = error("unused")
        override fun openBrain(tools: List<ToolSpec>, extraRules: String): Brain {
            if (openFails) throw IllegalStateException("boom")
            opened++
            return Brain { _ -> when (val next = script.removeFirst()) { is Turn -> next; else -> throw next as Exception } }
        }
    }
    private val tasks = FakeTaskRepository()
    private val reminders = FakeReminderScheduler()
    private val memory = FakeMemory()
    private val unused = object : AnswerRepository { override suspend fun answer(prompt: String): AnswerReply = error("not asked") }

    private fun TransformTestScope.newViewModel() = GoalsViewModel(
        NewAgentUseCase(
            assistant, memory, SearchNotesTool(AskNotesUseCase(mockk(), unused)), ListTasksTool(tasks),
            CreateTaskTool(tasks), SetReminderTool(reminders, fixedClock), RememberTool(memory),
        ),
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
    )

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    private fun calls(vararg c: ToolCall) = Turn(null, c.toList(), 100)
    private val planCall = ToolCall("makePlan", mapOf("steps" to JsonArray(listOf(JsonPrimitive("Check tasks"), JsonPrimitive("Add rent")))), "p")
    private val addRent = ToolCall("createTask", args("title" to "Pay rent"), "t")
    private val remindRent = ToolCall("setReminder", args("message" to "Pay rent", "when" to "2026-12-21T09:00"), "r")

    @Test fun showsThePlanAndEachStepThenWhatReallyChanged() = transformTest {
        script.addAll(listOf(calls(planCall), calls(addRent), Turn("Added the rent task.", emptyList(), 100)))
        val vm = newViewModel()
        vm.start("  Make sure I pay rent ")
        settle()
        var state = vm.state.value
        assertEquals("Make sure I pay rent", state.goal)
        assertTrue(state.running)
        assertEquals(listOf("Check tasks", "Add rent"), state.plan)
        assertEquals(Approval("Add task: Pay rent", isReminder = false), state.approval)
        assertTrue(tasks.saved.value.isEmpty())

        vm.start("Another goal") // ignored while running
        vm.answer(true)
        settle()
        state = vm.state.value
        assertFalse(state.running)
        assertNull(state.approval)
        assertEquals(Step.Answer("Added the rent task.", listOf("Add task: Pay rent"), 3, 300), state.end)
        assertEquals(listOf("Making a plan", "Plan shown above", "Adding a task: Pay rent", "Task added"), state.steps.mapNotNull(::stepLine).map { it.text })
        assertEquals(1, opened)
    }

    @Test fun dontAllowOnEverythingReportsNothingChanged() = transformTest {
        script.addAll(listOf(calls(addRent), calls(remindRent), Turn("All done!", emptyList(), 100)))
        val vm = newViewModel()
        vm.start("Pay rent")
        settle()
        vm.answer(false)
        settle()
        assertEquals(Approval("Remind you: Pay rent, at 2026-12-21 09:00", isReminder = true), vm.state.value.approval)
        vm.answer(false)
        settle()
        val end = vm.state.value.end as Step.Answer
        assertTrue(end.changes.isEmpty()) // the model says "All done!", the record says nothing changed
        assertEquals(2, vm.state.value.steps.mapNotNull(::stepLine).count { it.failed })
        assertTrue(tasks.saved.value.isEmpty() && reminders.scheduled.isEmpty())
    }

    @Test fun stopKeepsWhatWasAlreadyDone() = transformTest {
        script.addAll(listOf(calls(addRent), calls(remindRent)))
        val vm = newViewModel()
        vm.start("Pay rent")
        settle()
        vm.answer(true) // the task is added
        settle()
        assertTrue(vm.state.value.approval!!.isReminder)
        vm.stop() // while the reminder waits
        settle()
        val state = vm.state.value
        assertFalse(state.running)
        assertNull(state.approval)
        assertEquals(Step.Stopped(STOPPED_BY_YOU, listOf("Add task: Pay rent")), state.end)
        assertTrue(reminders.scheduled.isEmpty())
        vm.stop() // not running: nothing happens
        vm.answer(true) // nothing waiting: nothing happens
        assertEquals(Step.Stopped(STOPPED_BY_YOU, listOf("Add task: Pay rent")), vm.state.value.end)
    }

    @Test fun airplaneModeHalfwayStopsAndSaysWhatWasDone() = transformTest {
        script.addAll(listOf(calls(addRent), BrainError(AnswerError.OFFLINE)))
        val vm = newViewModel()
        vm.start("Pay rent")
        settle()
        vm.answer(true)
        settle()
        assertEquals(Step.Stopped("Couldn't reach the model: no connection", listOf("Add task: Pay rent")), vm.state.value.end)
        assertFalse(vm.state.value.running)
    }

    @Test fun anythingElseThatBreaksIsShownToo() = transformTest {
        openFails = true
        val vm = newViewModel()
        vm.start("Plan my week")
        settle()
        assertEquals(Step.Stopped("Something went wrong: boom", emptyList()), vm.state.value.end)
        assertFalse(vm.state.value.running)
    }

    @Test fun aNewGoalStartsClean() = transformTest {
        script.addAll(listOf(Turn("I can't book flights.", emptyList(), 50), Turn("Hi", emptyList(), 50)))
        val vm = newViewModel()
        vm.start("   ") // ignored
        settle()
        assertNull(vm.state.value.goal)
        vm.start("Book me a flight to Goa")
        settle()
        vm.notificationsOff()
        settle()
        assertTrue(vm.state.value.notificationsOff)
        vm.start("Say hi")
        settle()
        assertEquals(GoalsState(goal = "Say hi", end = Step.Answer("Hi", emptyList(), 1, 50)), vm.state.value)
        assertEquals(2, opened) // a new chat and a new agent for every goal
    }
}
