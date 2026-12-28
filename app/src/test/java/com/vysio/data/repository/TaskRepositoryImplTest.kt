package com.vysio.data.repository

import com.vysio.data.local.TaskEntity
import com.vysio.data.local.toEntity
import com.vysio.data.model.Task
import com.vysio.testing.FakeTaskDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskRepositoryImplTest {
    private val dao = FakeTaskDao()
    private val repo = TaskRepositoryImpl(dao)

    @Test fun addsOnceAndKeepsTheDueDateAsText() = runTest {
        assertTrue(repo.add("Call the plumber", LocalDate.of(2026, 12, 22)))
        assertFalse(repo.add("Call the plumber", null)) // the unique title
        assertTrue(repo.add("Buy milk", null))
        assertEquals(listOf("2026-12-22", null), dao.rows.value.map { it.due })
        assertEquals(
            listOf(Task(1, "Call the plumber", LocalDate.of(2026, 12, 22)), Task(2, "Buy milk", null)),
            repo.observeAll().first(),
        )
    }

    @Test fun ticksATaskOff() = runTest {
        repo.add("Pay rent", null)
        repo.setDone(1, true)
        assertTrue(repo.observeAll().first().single().done)
    }

    @Test fun openTasksAreTheOnesNotDone() = runTest {
        repo.add("Pay rent", LocalDate.of(2026, 12, 28))
        repo.add("Call mum", null)
        repo.add("Buy milk", LocalDate.of(2026, 12, 21))
        repo.setDone(1, true)
        assertEquals(listOf("Buy milk", "Call mum"), repo.open().map { it.title })
    }

    @Test fun mapsBothWays() {
        val task = Task(3, "Renew passport", LocalDate.of(2027, 1, 5), done = true)
        assertEquals(TaskEntity(3, "Renew passport", "2027-01-05", true), task.toEntity())
    }

    @Test fun aDeletedTasksTitleIsFreeAgain() = runTest {
        repo.add("Electricity bill", LocalDate.of(2026, 12, 18))
        repo.setDone(1, true)
        assertFalse(repo.add("Electricity bill", LocalDate.of(2027, 1, 18)))
        repo.delete(1)
        assertTrue(repo.add("Electricity bill", LocalDate.of(2027, 1, 18)))
        assertEquals("2027-01-18", dao.rows.value.single().due)
    }
}
