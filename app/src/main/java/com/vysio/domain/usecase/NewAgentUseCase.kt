package com.vysio.domain.usecase

import com.vysio.data.repository.AssistantRepository
import com.vysio.data.repository.MemoryRepository
import com.vysio.domain.agent.Agent
import com.vysio.domain.agent.agentRules
import com.vysio.domain.tools.ApprovalGate
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.ListTasksTool
import com.vysio.domain.tools.MakePlanTool
import com.vysio.domain.tools.RememberTool
import com.vysio.domain.tools.SearchNotesTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.tools.Suspicion
import com.vysio.domain.tools.ToolRunner
import com.vysio.domain.tools.warningApprove
import com.vysio.domain.tools.watchedBy
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** A new chat and a new Agent for every goal, so one goal can't confuse the next. */
class NewAgentUseCase @Inject constructor(
    private val assistant: AssistantRepository,
    private val memory: MemoryRepository,
    private val search: SearchNotesTool,
    private val listTasks: ListTasksTool,
    private val createTask: CreateTaskTool,
    private val setReminder: SetReminderTool,
    private val remember: RememberTool,
    private val clock: Clock,
) {
    operator fun invoke(gate: ApprovalGate, onPlan: (List<String>) -> Unit, maxSteps: Int = 8): Agent {
        val suspicion = Suspicion() // a note that gives orders puts a warning on the next Allow card
        val tools = listOf(MakePlanTool(onPlan), search.watchedBy(suspicion), listTasks, createTask, setReminder, remember)
        val brain = assistant.openBrain(tools.map { it.declaration }, agentRules(memory.facts()))
        val today = LocalDate.now(clock) // the model is told the time, so it may say the year
        return Agent(brain, ToolRunner(tools, warningApprove(gate, suspicion)), maxSteps, known = "$today ${today.year + 1} ${memory.facts()}")
    }
}
