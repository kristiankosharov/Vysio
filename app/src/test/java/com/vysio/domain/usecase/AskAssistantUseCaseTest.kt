package com.vysio.domain.usecase

import com.vysio.data.model.AnswerError
import com.vysio.data.model.ModelTurn
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolResult
import com.vysio.data.model.ToolSpec
import com.vysio.data.repository.AssistantChat
import com.vysio.data.repository.AssistantRepository
import com.vysio.domain.model.AssistantReply
import com.vysio.domain.model.ToolRun
import com.vysio.domain.model.isOverdue
import com.vysio.data.model.Task
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ToolRunner
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.args
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AskAssistantUseCaseTest {

    /** Plays back the model's turns in order and keeps what it was sent. */
    private class ScriptedAssistant(vararg turns: ModelTurn) : AssistantRepository, AssistantChat {
        val turns = ArrayDeque(turns.toList())
        var specs: List<ToolSpec> = emptyList()
        val messages = mutableListOf<String>()
        val results = mutableListOf<List<ToolResult>>()
        override fun openChat(tools: List<ToolSpec>, extraRules: String): AssistantChat { specs = tools; return this }
        override fun openBrain(tools: List<ToolSpec>, extraRules: String) = error("Ask doesn't use the agent")
        override suspend fun send(message: String): ModelTurn { messages += message; return turns.removeFirst() }
        override suspend fun sendResults(results: List<ToolResult>): ModelTurn { this.results += results; return turns.removeFirst() }
    }

    private val tasks = FakeTaskRepository()
    private val runner = ToolRunner(listOf(CreateTaskTool(tasks))) { _, _ -> true }
    private val created = buildJsonObject { put("status", "created") }

    @Test fun aPlainAnswerNeedsNoTools() = runTest {
        val assistant = ScriptedAssistant(ModelTurn.Text("Hi!"))
        assertEquals(AssistantReply.Said("Hi!"), AskAssistantUseCase(assistant)("hello", runner))
        assertEquals(listOf("createTask"), assistant.specs.map { it.name })
        assertTrue(assistant.results.isEmpty())
    }

    @Test fun runsEveryCallAndSendsTheResultsBackTogether() = runTest {
        val assistant = ScriptedAssistant(
            ModelTurn.Calls(listOf(
                ToolCall("createTask", args("title" to "Call the plumber"), "a"),
                ToolCall("createTask", args("title" to "Pay rent", "due" to "2026-12-21"), "b"),
            )),
            ModelTurn.Text("Added both."),
        )
        val ran = mutableListOf<ToolRun>()

        val reply = AskAssistantUseCase(assistant)("add two tasks", runner) { ran += it }

        assertEquals(AssistantReply.Said("Added both."), reply)
        assertEquals(listOf(ToolResult("createTask", created, "a"), ToolResult("createTask", created, "b")), assistant.results.single())
        assertEquals(listOf(ToolRun("createTask", created), ToolRun("createTask", created)), ran)
        assertEquals(2, tasks.observeAll().first().size)
    }

    @Test fun searchesThenActsInASecondRound() = runTest {
        val assistant = ScriptedAssistant(
            ModelTurn.Calls(listOf(ToolCall("createTask", args("title" to "Find the dentist"), "a"))),
            ModelTurn.Calls(listOf(ToolCall("createTask", args("title" to "Call the dentist"), "b"))),
            ModelTurn.Text("Done."),
        )
        val ran = mutableListOf<ToolRun>()
        assertEquals(AssistantReply.Said("Done."), AskAssistantUseCase(assistant)("go", runner) { ran += it })
        assertEquals(2, ran.size)
        assertEquals(2, assistant.results.size) // one message of results per round
        assertEquals(listOf("Find the dentist", "Call the dentist"), tasks.saved.value.map { it.title })
    }

    @Test fun stopsAfterMaxRounds() = runTest {
        val loop = (1..AskAssistantUseCase.MAX_ROUNDS + 1).map { ModelTurn.Calls(listOf(ToolCall("createTask", args("title" to "t$it"), null))) }
        val assistant = ScriptedAssistant(*loop.toTypedArray())
        assertEquals(AssistantReply.Said(AskAssistantUseCase.TOO_MANY_STEPS), AskAssistantUseCase(assistant)("go", runner))
        assertEquals(AskAssistantUseCase.MAX_ROUNDS, tasks.saved.value.size) // the last call never ran
    }

    @Test fun aLaterMessageContinuesTheSameChat() = runTest {
        val assistant = ScriptedAssistant(ModelTurn.Text("When?"), ModelTurn.Text("OK, 4 pm."))
        val useCase = AskAssistantUseCase(assistant)
        val chat = useCase.openChat(runner)
        useCase("set a reminder for the dentist", runner, chat)
        assertEquals(AssistantReply.Said("OK, 4 pm."), useCase("at 4 pm", runner, chat))
        assertEquals(listOf("set a reminder for the dentist", "at 4 pm"), assistant.messages)
    }

    @Test fun anyTurnCanFail() = runTest {
        assertEquals(
            AssistantReply.Failed(AnswerError.OFFLINE),
            AskAssistantUseCase(ScriptedAssistant(ModelTurn.Failed(AnswerError.OFFLINE)))("hi", runner),
        )
        val second = ScriptedAssistant(ModelTurn.Calls(listOf(ToolCall("createTask", args("title" to "x"), null))), ModelTurn.Failed(AnswerError.QUOTA))
        assertEquals(AssistantReply.Failed(AnswerError.QUOTA), AskAssistantUseCase(second)("hi", runner))
        assertEquals(1, tasks.saved.value.size) // the task was still added: the reply says what ran

        val calls = (1..AskAssistantUseCase.MAX_ROUNDS).map { ModelTurn.Calls(listOf(ToolCall("createTask", args("title" to "y$it"), null))) }
        val last = ScriptedAssistant(*(calls + ModelTurn.Failed(AnswerError.SERVICE)).toTypedArray())
        assertEquals(AssistantReply.Failed(AnswerError.SERVICE), AskAssistantUseCase(last)("hi", runner))
    }

    @Test fun theLastRoundCanAnswer() = runTest {
        val calls = (1..AskAssistantUseCase.MAX_ROUNDS).map { ModelTurn.Calls(listOf(ToolCall("createTask", args("title" to "z$it"), null))) }
        val assistant = ScriptedAssistant(*(calls + ModelTurn.Text("All done.")).toTypedArray())
        assertEquals(AssistantReply.Said("All done."), AskAssistantUseCase(assistant)("hi", runner))
    }

    @Test fun manageTasksWatchesAndTicks() = runTest {
        tasks.add("Pay rent", null)
        val manage = ManageTasksUseCase(tasks)
        manage.setDone(1, true)
        assertTrue(manage.observe().first().single().done)
    }

    @Test fun overdueMeansNotDoneAndPastItsDay() {
        val today = LocalDate.of(2026, 12, 20)
        assertTrue(Task(1, "a", LocalDate.of(2026, 12, 19)).isOverdue(today))
        assertFalse(Task(1, "a", today).isOverdue(today))
        assertFalse(Task(1, "a", null).isOverdue(today))
        assertFalse(Task(1, "a", LocalDate.of(2026, 12, 1), done = true).isOverdue(today))
    }
}
