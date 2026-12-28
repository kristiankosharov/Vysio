package com.vysio.domain.usecase

import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import com.vysio.domain.model.ActionKind
import com.vysio.domain.model.Block
import com.vysio.domain.tools.CreateTaskTool
import com.vysio.domain.tools.SetReminderTool
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.FakeReminderScheduler
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.fixedClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ScreenActionUseCaseTest {
    private val bill = Note(id = 1, kind = NoteKind.BILL, title = "Electricity bill", text = "", date = LocalDate.of(2026, 12, 28), amount = 1840.0, todos = emptyList(), photoPath = null)
    private val groceries = bill.copy(id = 2, title = "Groceries", date = null, amount = null)
    private val reminders = FakeReminderScheduler()
    private val tasks = FakeTaskRepository()
    private val actions = ScreenActionUseCase(FakeNoteRepository(listOf(bill, groceries)), SetReminderTool(reminders, fixedClock), CreateTaskTool(tasks))

    @Test fun theAllowCardSaysWhatWillHappen() = runTest {
        assertEquals(ActionPlan("Set a reminder on 27 Dec for Electricity bill?", true), actions.plan(Block.Action(ActionKind.REMIND_DAY_BEFORE, 1, "x")))
        assertEquals(ActionPlan("Add the task \"Electricity bill\", due 28 Dec?", false), actions.plan(Block.Action(ActionKind.ADD_TASK, 1, "x")))
        assertEquals(ActionPlan("Add the task \"Groceries\"?", false), actions.plan(Block.Action(ActionKind.ADD_TASK, 2, "x")))
        assertNull(actions.plan(Block.Action(ActionKind.REMIND_DAY_BEFORE, 2, "x"))) // no date any more
        assertNull(actions.plan(Block.Action(ActionKind.ADD_TASK, 9, "x"))) // deleted
    }

    @Test fun afterAllowVysiosOwnToolsDoTheWork() = runTest {
        assertEquals("Reminder set for 27 Dec, 9:00.", actions.run(Block.Action(ActionKind.REMIND_DAY_BEFORE, 1, "x")))
        assertEquals(LocalDateTime.of(2026, 12, 27, 9, 0), reminders.scheduled.single().at)
        assertEquals("Added \"Electricity bill\" to Tasks.", actions.run(Block.Action(ActionKind.ADD_TASK, 1, "x")))
        assertEquals(LocalDate.of(2026, 12, 28), tasks.saved.value.single().due)
        assertEquals("\"Electricity bill\" is already on your list.", actions.run(Block.Action(ActionKind.ADD_TASK, 1, "x")))
        assertEquals("That note is gone.", actions.run(Block.Action(ActionKind.ADD_TASK, 9, "x")))
        assertEquals("That note has no date.", actions.run(Block.Action(ActionKind.REMIND_DAY_BEFORE, 2, "x")))
    }

    @Test fun aReminderInThePastIsTheToolsError() = runTest {
        val old = ScreenActionUseCase(FakeNoteRepository(listOf(bill.copy(date = LocalDate.of(2026, 12, 1)))), SetReminderTool(reminders, fixedClock), CreateTaskTool(tasks))
        assertEquals(true, old.run(Block.Action(ActionKind.REMIND_DAY_BEFORE, 1, "x")).contains("is in the past"))
        assertEquals("1 Dec", ScreenActionUseCase.shortDate(LocalDate.of(2026, 12, 1)))
    }
}
