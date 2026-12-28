package com.vysio.ui.conversation

import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.ui.components.FeedbackStage
import androidx.appstate.transform.testing.TransformTestScope
import com.vysio.data.model.Feature
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.AnswerError
import com.vysio.data.model.AnswerReply
import com.vysio.data.model.BrainError
import com.vysio.data.model.BrainMessage
import com.vysio.data.model.ToolCall
import com.vysio.data.model.ToolSpec
import com.vysio.data.model.Turn
import com.vysio.data.repository.AnswerRepository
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
import kotlinx.coroutines.async
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class ConversationViewModelTest {
    /** Each turn is a reply, or an exception to throw: a scripted brain, no network. */
    private val script = ArrayDeque<Any>()
    private val received = mutableListOf<BrainMessage>()
    private var opened = 0
    private var openFails = false
    private val assistant = object : AssistantRepository {
        override fun openBrain(tools: List<ToolSpec>, extraRules: String): Brain {
            if (openFails) throw IllegalStateException("boom")
            opened++
            return Brain { message ->
                received += message
                when (val next = script.removeFirst()) { is Turn -> next; else -> throw next as Exception }
            }
        }
    }
    private val tasks = FakeTaskRepository()
    private val reminders = FakeReminderScheduler()
    private val memory = FakeMemory()
    private val unused = object : AnswerRepository { override suspend fun answer(prompt: String, feature: Feature): AnswerReply = error("not asked") }

    /** The phone's clock, moved by the test. */
    private val clock = object : Clock() {
        var now: Instant = fixedClock.instant()
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?) = this
    }

    private fun TransformTestScope.newViewModel() = ConversationViewModel(
        NewAgentUseCase(
            assistant, memory, SearchNotesTool(AskNotesUseCase(mockk(), unused)), ListTasksTool(tasks),
            CreateTaskTool(tasks), SetReminderTool(reminders, fixedClock), RememberTool(memory), fixedClock,
        ),
        clock,
        stateDispatcher = testDispatcher,
        scope = backgroundScope,
        sendFeedback = { feedback += it },
    )
    private val feedback = mutableListOf<Feedback>()

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    private fun calls(vararg c: ToolCall) = Turn(null, c.toList(), 100)
    private fun says(text: String) = Turn(text, emptyList(), 50)
    private val planCall = ToolCall("makePlan", mapOf("steps" to JsonArray(listOf(JsonPrimitive("Check tasks"), JsonPrimitive("Add rent")))), "p")
    private val addRent = ToolCall("createTask", args("title" to "Pay rent"), "t")
    private val remindRent = ToolCall("setReminder", args("message" to "Pay rent", "when" to "2026-12-21T09:00"), "r")

    private val ConversationViewModel.exchanges get() = state.value.items.filterIsInstance<Item.Exchange>()

    @Test fun feedbackIsSentOncePerAnswerWithItsReason() = transformTest {
        script.addAll(listOf(says("Friday."), says("It's in the rent note.")))
        val vm = newViewModel()
        vm.send("When is rent due?")
        settle()
        vm.send("How much?")
        settle()
        val (first, second) = vm.exchanges
        vm.thumbsUp(first.id)
        vm.thumbsUp(first.id) // once only
        vm.thumbsDown(second.id)
        settle()
        assertEquals(FeedbackStage.WHY, vm.exchanges[1].feedback)
        vm.why(second.id, FeedbackReason.TOO_LONG)
        vm.why(second.id, FeedbackReason.WRONG)
        settle()
        assertEquals(listOf(FeedbackStage.SENT, FeedbackStage.SENT), vm.exchanges.map { it.feedback })
        assertEquals(listOf(Feedback(Feature.AGENT, true), Feedback(Feature.AGENT, false, FeedbackReason.TOO_LONG)), feedback)
    }

    @Test fun aQuestionThenAFollowUpInTheSameChat() = transformTest {
        script.addAll(listOf(says("Friday the 3rd."), says("It's in the rent note.")))
        val vm = newViewModel()
        vm.send("  When is the rent due? ")
        settle()
        vm.send("How much?")
        settle()
        val (first, second) = vm.exchanges
        assertEquals("When is the rent due?", first.said)
        assertEquals(Step.Answer("Friday the 3rd.", emptyList(), 1, 50), first.end)
        assertEquals(Step.Answer("It's in the rent note.", emptyList(), 1, 50), second.end)
        assertEquals(1, opened) // one chat: the follow-up knows what "how much" is about
        assertEquals(listOf(BrainMessage.Goal("When is the rent due?"), BrainMessage.Goal("How much?")), received)
        assertFalse(vm.state.value.running)
    }

    @Test fun aJobShowsThePlanAsksAndSaysWhatReallyChanged() = transformTest {
        script.addAll(listOf(calls(planCall), calls(addRent), says("Added the rent task.")))
        val vm = newViewModel()
        vm.send("Make sure I pay rent")
        settle()
        assertTrue(vm.state.value.running)
        assertEquals(listOf("Check tasks", "Add rent"), vm.exchanges.single().plan)
        assertEquals(Approval("Add task: Pay rent", isReminder = false), vm.state.value.approval)

        vm.send("Another message") // ignored while running
        vm.answer(true)
        settle()
        val e = vm.exchanges.single()
        assertNull(vm.state.value.approval)
        assertEquals(Step.Answer("Added the rent task.", listOf("Add task: Pay rent"), 3, 250), e.end)
        assertEquals(4, e.steps.size)
        assertEquals(1, tasks.saved.value.size)
    }

    @Test fun dontAllowMeansNothingChangedWhateverTheModelSays() = transformTest {
        script.addAll(listOf(calls(addRent), calls(remindRent), says("All done!")))
        val vm = newViewModel()
        vm.send("Pay rent")
        settle()
        vm.answer(false)
        settle()
        assertTrue(vm.state.value.approval!!.isReminder)
        vm.answer(false)
        settle()
        val e = vm.exchanges.single()
        assertTrue((e.end as Step.Answer).changes.isEmpty())
        assertEquals(2, e.steps.mapNotNull(::stepLine).count { it.failed })
        assertTrue(tasks.saved.value.isEmpty() && reminders.scheduled.isEmpty())
    }

    @Test fun aSpokenMessageGetsItsEndReadOut() = transformTest {
        script.addAll(listOf(says("Friday at nine."), BrainError(AnswerError.OFFLINE), says("")))
        val vm = newViewModel()
        val first = backgroundScope.async { vm.reply("when is the dentist") }
        settle()
        assertEquals("Friday at nine.", first.await())
        assertTrue(vm.exchanges.single().spoken)

        val second = backgroundScope.async { vm.reply("and the rent") }
        settle()
        assertEquals("I stopped. Couldn't reach the model: no connection", second.await()) // a stop is said, never hidden

        val third = backgroundScope.async { vm.reply("hello?") }
        settle()
        assertEquals(NO_ANSWER, third.await())
        assertEquals(2, opened) // the stop dropped the chat: a half-finished turn is never continued

        assertEquals("", backgroundScope.async { vm.reply("   ") }.also { settle() }.await())
    }

    @Test fun stopKeepsWhatWasDoneAndStartsAFreshChat() = transformTest {
        script.addAll(listOf(calls(addRent), calls(remindRent), says("Hi")))
        val vm = newViewModel()
        vm.send("Pay rent")
        settle()
        vm.answer(true)
        settle()
        assertTrue(vm.state.value.approval!!.isReminder)
        val spoken = backgroundScope.async { vm.reply("busy") } // ignored while running
        settle()
        assertEquals("", spoken.await())

        vm.stop()
        settle()
        assertFalse(vm.state.value.running)
        assertNull(vm.state.value.approval)
        assertEquals(Step.Stopped(STOPPED_BY_YOU, listOf("Add task: Pay rent")), vm.exchanges.single().end)
        assertTrue(reminders.scheduled.isEmpty())
        vm.stop() // nothing running: nothing happens
        vm.answer(true) // nothing waiting: nothing happens

        vm.send("Hello")
        settle()
        assertEquals(2, opened)
    }

    @Test fun goingToTheBackgroundEndsTheTurn() = transformTest {
        script.add(calls(addRent))
        val vm = newViewModel()
        vm.send("Pay rent")
        settle()
        vm.end()
        settle()
        assertEquals(Step.Stopped(ENDED_IN_BACKGROUND, emptyList()), vm.exchanges.single().end)
        assertTrue(tasks.saved.value.isEmpty())
    }

    @Test fun anythingElseThatBreaksIsShownToo() = transformTest {
        openFails = true
        val vm = newViewModel()
        vm.send("Plan my week")
        settle()
        assertEquals(Step.Stopped("Something went wrong: boom", emptyList()), vm.exchanges.single().end)
        assertFalse(vm.state.value.running)
    }

    @Test fun afterALongBreakANewChatStartsAndSaysSo() = transformTest {
        script.addAll(listOf(says("A"), says("B"), says("C")))
        val vm = newViewModel()
        vm.send("one")
        settle()
        clock.now = clock.now + Duration.ofMinutes(20)
        vm.send("two")
        settle()
        assertEquals(1, opened)
        clock.now = clock.now + ConversationViewModel.BREAK + Duration.ofSeconds(1)
        vm.send("three")
        settle()
        assertEquals(2, opened)
        assertEquals(Item.Notice(2, FRESH_AFTER_A_BREAK), vm.state.value.items[2])
    }

    @Test fun newConversationClearsTheScreenButNotARunningTurn() = transformTest {
        script.addAll(listOf(calls(addRent), says("Hi")))
        val vm = newViewModel()
        vm.send("Pay rent")
        settle()
        vm.newConversation() // ignored while running
        assertEquals(1, vm.exchanges.size)
        vm.answer(false)
        settle()
        script.add(says("Fresh"))
        vm.newConversation()
        settle()
        assertTrue(vm.state.value.items.isEmpty())
        vm.send("Hello")
        settle()
        assertEquals(2, opened)
    }

    @Test fun aLiveSessionIsWrittenIntoTheConversationAsItGoes() = transformTest {
        val vm = newViewModel()
        assertTrue(vm.liveStarted())
        assertFalse(vm.liveStarted()) // one at a time
        settle()
        assertTrue(vm.state.value.live)
        assertEquals(listOf(Item.Live(0, active = true)), vm.state.value.items)

        vm.send("What's due?") // the bar shows the live controls: nothing is typed meanwhile
        vm.newConversation()   // nor cleared
        val saying = listOf(LiveLine(true, "What's due?"), LiveLine(false, "Rent, on", final = false))
        vm.liveHeard(saying)
        vm.liveHeard(emptyList()) // Agora clears its own at the end: what we have is kept
        vm.liveRan(listOf(Happened("Searched notes")))
        settle()
        assertEquals(listOf(Item.Live(0, saying, listOf(Happened("Searched notes")), active = true)), vm.state.value.items)

        vm.liveEnded()
        vm.liveHeard(listOf(LiveLine(true, "late"))) // after the end: ignored
        settle()
        assertFalse(vm.state.value.live)
        val done = listOf(LiveLine(true, "What's due?"), LiveLine(false, "Rent, on"))
        assertEquals(listOf(Item.Live(0, done, listOf(Happened("Searched notes")))), vm.state.value.items)
    }

    @Test fun aLiveSessionWithNothingInItLeavesOnlyWhyItStopped() = transformTest {
        val vm = newViewModel()
        vm.liveEnded() // not live: nothing
        vm.liveStarted()
        vm.liveEnded("Server down")
        vm.micDenied()
        settle()
        assertEquals(listOf(Item.Notice(1, liveFailed("Server down")), Item.Notice(2, MIC_DENIED)), vm.state.value.items)
    }

    @Test fun noLiveSessionWhileATurnRuns() = transformTest {
        script.add(says("Rent, on Friday."))
        val vm = newViewModel()
        vm.send("What's due?")
        assertFalse(vm.liveStarted())
        settle()
    }

    @Test fun noticesAreAddedInOrder() = transformTest {
        val vm = newViewModel()
        vm.send("   ") // nothing
        vm.notificationsOff()
        vm.noRecognizer()
        vm.liveUnavailable()
        settle()
        assertEquals(
            listOf(Item.Notice(0, NOTIFICATIONS_OFF), Item.Notice(1, NO_RECOGNIZER), Item.Notice(2, LIVE_SERVER_DOWN)),
            vm.state.value.items,
        )
    }
}
