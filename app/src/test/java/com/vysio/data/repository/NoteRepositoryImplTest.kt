package com.vysio.data.repository

import com.vysio.data.local.NoteDao
import com.vysio.data.local.NoteEntity
import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class NoteRepositoryImplTest {

    /** An in-memory NoteDao: the repository's job is only the mapping, so that's what is tested. */
    private class FakeDao : NoteDao {
        val rows = MutableStateFlow<List<NoteEntity>>(emptyList())
        override suspend fun insert(note: NoteEntity): Long {
            val id = rows.value.size + 1L
            rows.value = listOf(note.copy(id = id)) + rows.value
            return id
        }
        override fun all(): Flow<List<NoteEntity>> = rows
        override suspend fun list(): List<NoteEntity> = rows.value
        override suspend fun byId(id: Long): NoteEntity? = rows.value.firstOrNull { it.id == id }
        override suspend fun demoIds(): List<Long> = rows.value.filter { it.demo }.map { it.id }
        override suspend fun deleteDemo() { rows.value = rows.value.filterNot { it.demo } }
    }

    private val dao = FakeDao()
    private val repository = NoteRepositoryImpl(dao)

    private val note = Note(
        kind = NoteKind.INVITE, title = "Party", text = "Come at 8",
        date = LocalDate.of(2026, 12, 31), amount = null, todos = listOf("Bring cake", "RSVP"),
        photoPath = "/p.jpg", createdAt = 5,
    )

    @Test fun insertStoresTheRowAndReturnsItsId() = runTest {
        assertEquals(1L, repository.insert(note))
        val row = dao.rows.value.single()
        assertEquals("invite", row.kind)
        assertEquals("2026-12-31", row.date)
        assertEquals("Bring cake\nRSVP", row.todos)
    }

    @Test fun readsComeBackAsDomainNotes() = runTest {
        val id = repository.insert(note)
        val expected = note.copy(id = id)
        assertEquals(listOf(expected), repository.observeAll().first())
        assertEquals(listOf(expected), repository.getAll())
        assertEquals(expected, repository.getById(id))
        assertNull(repository.getById(99))
    }
}
