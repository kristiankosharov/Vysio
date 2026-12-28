package com.vysio.ui.week

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.FeedbackReason
import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import com.vysio.domain.model.ActionKind
import com.vysio.domain.model.Block
import com.vysio.domain.model.Designed
import com.vysio.domain.model.Screen
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.domain.usecase.ScreenActionUseCase
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.FakeReminderScheduler
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.fixedClock
import com.vysio.ui.components.Approval
import com.vysio.ui.components.FeedbackStage
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ThisWeekViewModelTest {
    private val bill = Note(id = 1, kind = NoteKind.BILL, title = "Rent", text = "", date = LocalDate.of(2026, 12, 28), amount = 900.0, todos = emptyList(), photoPath = null)
    private val notes = FakeNoteRepository(listOf(bill))
    private val tasks = FakeTaskRepository()
    private val reminders = FakeReminderScheduler()
    private val addRent = Block.Action(ActionKind.ADD_TASK, 1, "Add \"Rent\" to tasks")
    private val shown = Designed.Shown(Screen(listOf(Block.Heading("This week"), addRent), dropped = 1))
    private var next: suspend (String) -> Designed = { shown }
    private val asked = mutableListOf<String>()
    private val feedback = mutableListOf<Feedback>()

    private fun TransformTestScope.newViewModel() = ThisWeekViewModel(
        { asked += it; next(it) },
        ScreenActionUseCase(notes, SetReminderTool(reminders, fixedClock), CreateTaskTool(tasks)),
        notes.saved,
        { feedback += it },
        testDispatcher,
        backgroundScope,
    )

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    @Test fun asksShowsTheScreenAndAButtonWaitsForAllow() = transformTest {
        val vm = newViewModel()
        vm.ask("  ") // blank: nothing
        vm.ask("  This week ")
        settle()
        assertEquals(listOf("This week"), asked)
        assertEquals(WeekPhase.Shown(shown), vm.state.value.phase)
        assertEquals(listOf(bill), vm.state.value.notes)

        vm.onAction(addRent)
        settle()
        assertEquals(Approval("Add the task \"Rent\", due 28 Dec?", isReminder = false), vm.state.value.approval)
        assertTrue(tasks.saved.value.isEmpty()) // nothing until Allow
        vm.ask("Another") // ignored while asking
        vm.answer(true)
        settle()
        assertNull(vm.state.value.approval)
        assertEquals("Added \"Rent\" to Tasks.", vm.state.value.message)
        assertEquals("Rent", tasks.saved.value.single().title)
        assertEquals(1, asked.size)

        vm.onAction(Block.Action(ActionKind.REMIND_DAY_BEFORE, 1, "x"))
        settle()
        vm.answer(false)
        settle()
        assertEquals("Nothing was changed.", vm.state.value.message)
        assertTrue(reminders.scheduled.isEmpty())

        vm.onAction(Block.Action(ActionKind.ADD_TASK, 9, "x"))
        settle()
        assertEquals("That note changed. Ask again.", vm.state.value.message)
        vm.notificationsOff()
        settle()
        assertTrue(vm.state.value.message!!.startsWith("Notifications are off"))
    }

    @Test fun loadingThenTheFallbackAndANewRequestWins() = transformTest {
        val slow = CompletableDeferred<Designed>()
        next = { slow.await() }
        val vm = newViewModel()
        vm.ask("What should I buy?")
        settle()
        assertEquals(WeekPhase.Loading, vm.state.value.phase)
        next = { Designed.Fallback("Couldn't reach Gemini. Check your connection.") }
        vm.ask("Plan my Saturday")
        settle()
        slow.complete(shown) // the old request is cancelled: it never shows
        settle()
        assertEquals(WeekPhase.Fallback("Couldn't reach Gemini. Check your connection."), vm.state.value.phase)
        vm.thumbsUp() // no designed screen, no feedback
        assertTrue(feedback.isEmpty())
    }

    @Test fun feedbackOnceForTheDesignedScreen() = transformTest {
        val vm = newViewModel()
        vm.ask("This week")
        settle()
        vm.thumbsDown()
        settle()
        assertEquals(FeedbackStage.WHY, vm.state.value.feedback)
        vm.why(FeedbackReason.NOT_IN_NOTES)
        vm.thumbsUp()
        settle()
        assertEquals(FeedbackStage.SENT, vm.state.value.feedback)
        assertEquals(listOf(Feedback(Feature.DESIGN_SCREEN, false, FeedbackReason.NOT_IN_NOTES)), feedback)
        vm.ask("Again")
        settle()
        assertEquals(FeedbackStage.NONE, vm.state.value.feedback) // a new screen can be rated again
        assertEquals(3, weekSuggestions.size)
    }

    @Test fun anotherTapCancelsTheActionWaitingAndStartsTheNewOne() = transformTest {
        val vm = newViewModel()
        vm.onAction(addRent)
        vm.onAction(addRent) // a double tap
        settle()
        vm.onAction(Block.Action(ActionKind.REMIND_DAY_BEFORE, 1, "x"))
        settle()
        assertTrue(vm.state.value.approval!!.isReminder)
        vm.answer(true)
        settle()
        assertNull(vm.state.value.approval)
        assertTrue(tasks.saved.value.isEmpty()) // the replaced one never ran
        assertEquals(1, reminders.scheduled.size)
        assertEquals("Reminder set for 27 Dec, 9:00.", vm.state.value.message)
    }
}
