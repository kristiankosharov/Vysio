package com.vysio.domain.usecase

import com.vysio.data.model.AnswerReply
import com.vysio.data.model.BrainMessage
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn
import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.AssistantChat
import com.vysio.data.repository.AssistantRepository
import com.vysio.data.repository.Brain
import com.vysio.domain.agent.Step
import com.vysio.domain.agent.agentRules
import com.vysio.domain.tools.ApprovalGate
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ListTasksTool
import com.vysio.domain.tools.RememberTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.testing.FakeMemory
import com.vysio.testing.FakeReminderScheduler
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.args
import com.vysio.testing.fixedClock
import io.mockk.mockk
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewAgentUseCaseTest {
    private val memory = FakeMemory("prefers reminders at 8 am", "has a cat")
    private val tasks = FakeTaskRepository()
    private var specs: List<ToolSpec> = emptyList()
    private var rules = ""
    private val turns = ArrayDeque<Turn>()
    private val assistant = object : AssistantRepository {
        override fun openChat(tools: List<ToolSpec>, extraRules: String): AssistantChat = error("Goals don't use the chat")
        override fun openBrain(tools: List<ToolSpec>, extraRules: String): Brain {
            specs = tools; rules = extraRules
            return Brain { _: BrainMessage -> turns.removeFirst() }
        }
    }
    private val unused = object : AnswerRepository { override suspend fun answer(prompt: String): AnswerReply = error("not asked") }
    private val useCase = NewAgentUseCase(
        assistant, memory,
        SearchNotesTool(AskNotesUseCase(mockk(), unused)),
        ListTasksTool(tasks), CreateTaskTool(tasks), SetReminderTool(FakeReminderScheduler(), fixedClock), RememberTool(memory),
    )

    @Test fun everyGoalGetsTheSixToolsAndWhatIsRemembered() {
        useCase(ApprovalGate(), onPlan = {})
        assertEquals(listOf("makePlan", "searchNotes", "listTasks", "createTask", "setReminder", "remember"), specs.map { it.name })
        assertTrue(rules.endsWith("What you remember about the user:\nprefers reminders at 8 am; has a cat"))
    }

    @Test fun thePlanGoesToTheScreenAndWritesWaitForTheGate() = runTest {
        var plan: List<String> = emptyList()
        val gate = ApprovalGate()
        turns += Turn(null, listOf(ToolCall("makePlan", mapOf("steps" to JsonArray(listOf(JsonPrimitive("Look"), JsonPrimitive("Add")))), "1")), 5)
        turns += Turn(null, listOf(ToolCall("createTask", args("title" to "Pay rent"), "2")), 5)
        turns += Turn("Added the rent task.", emptyList(), 5)

        val steps = async { useCase(gate, onPlan = { plan = it }).run("Make sure I pay rent").toList() }
        runCurrent()
        assertEquals(listOf("Look", "Add"), plan)
        assertEquals("Add task: Pay rent", gate.pending.value?.text)
        assertTrue(tasks.saved.value.isEmpty()) // nothing until Allow
        gate.pending.value!!.answer.complete(true)

        assertEquals(Step.Answer("Added the rent task.", listOf("Add task: Pay rent"), 3, 15), steps.await().last())
        assertEquals("Pay rent", tasks.saved.value.single().title)
    }

    @Test fun rulesSayNothingYetWithNoFacts() {
        assertTrue(agentRules(emptyList()).endsWith("What you remember about the user:\nnothing yet"))
        assertTrue(agentRules(emptyList()).startsWith("Work towards the user's goal in small steps:\n1. If it needs more than one step, call makePlan first."))
    }

    @Test fun memoryCanBeSeenAndForgotten() = runTest {
        val manage = ManageMemoryUseCase(memory)
        manage.forget("has a cat")
        assertEquals(listOf("prefers reminders at 8 am"), manage.observe().first())
        manage.forgetAll()
        assertEquals(emptyList<String>(), memory.facts())
    }
}
