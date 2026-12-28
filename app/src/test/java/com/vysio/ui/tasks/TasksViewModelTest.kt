package com.vysio.ui.tasks

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.Task
import com.vysio.domain.usecase.ManageTasksUseCase
import com.vysio.testing.FakeTaskRepository
import com.vysio.testing.fixedClock
import com.vysio.ui.components.pretty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TasksViewModelTest {
    private val late = Task(1, "Pay the electricity bill", LocalDate.of(2026, 12, 18))
    private val soon = Task(2, "Call the plumber", LocalDate.of(2026, 12, 22))
    private val someday = Task(3, "Buy milk", null)
    private val tasks = FakeTaskRepository(listOf(late, soon, someday))

    private fun TransformTestScope.newViewModel() =
        TasksViewModel(ManageTasksUseCase(tasks), fixedClock, stateDispatcher = testDispatcher, scope = backgroundScope)

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    @Test fun marksOverdueTasksAndTicksThemOff() = transformTest {
        val vm = newViewModel()
        assertNull(vm.state.value.rows) // loading
        settle()
        assertEquals(listOf(TaskRow(late, true), TaskRow(soon, false), TaskRow(someday, false)), vm.state.value.rows)

        vm.setDone(1, true)
        settle()
        assertEquals(TaskRow(late.copy(done = true), false), vm.state.value.rows!!.first()) // done: not overdue any more
    }

    @Test fun dueLinesAndSummary() {
        assertEquals("Overdue · ${late.due!!.pretty()}", dueLine(TaskRow(late, true)))
        assertEquals("Due ${soon.due!!.pretty()}", dueLine(TaskRow(soon, false)))
        assertNull(dueLine(TaskRow(someday, false)))

        assertEquals("3 to do · 1 overdue", tasksSummary(listOf(TaskRow(late, true), TaskRow(soon, false), TaskRow(someday, false))))
        assertEquals("1 to do", tasksSummary(listOf(TaskRow(soon, false), TaskRow(someday.copy(done = true), false))))
    }

    @Test fun aSwipedTaskIsGone() = transformTest {
        val vm = newViewModel()
        settle()
        vm.delete(1)
        settle()
        assertEquals(listOf(soon, someday), vm.state.value.rows!!.map { it.task })
    }
}
