package com.vysio.data.exam

import com.vysio.data.local.ChunkEntity
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.repository.EmbeddingRepositoryImpl
import com.vysio.testing.FakeEmbedderProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamNotebookTest {

    @Test fun opensTheTenNotesOnce() = runTest {
        val book = ExamNotebook(EmbeddingRepositoryImpl(FakeEmbedderProvider()))
        assertEquals(EmbeddingOutcome.Done(10), book.open())
        assertEquals(EmbeddingOutcome.Done(0), book.open()) // already saved and indexed
        val notes = book.notes.getAll()
        assertEquals((1L..10L).toList(), notes.map { it.id })
        assertEquals(notes, book.notes.observeAll().first())
        assertEquals("Rent", book.notes.getById(8)?.title)
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L), book.index.chunks().map { it.noteId }.toSet())
    }

    @Test fun noModelNoNotebook() = runTest {
        val book = ExamNotebook(EmbeddingRepositoryImpl(FakeEmbedderProvider(null)))
        assertTrue(book.open() is EmbeddingOutcome.ModelMissing)
        assertTrue(book.index.chunks().isEmpty())
    }

    @Test fun chunksAreKeptPerNoteAndPerModel() = runTest {
        val dao = InMemoryChunkDao()
        dao.insert(listOf(piece(1, "a"), piece(2, "a"), piece(2, "b")))
        assertEquals(listOf(1L, 2L), dao.indexedNotes())
        dao.deleteNote(1)
        assertEquals(listOf(2L), dao.indexedNotes())
        dao.deleteOtherModels("b")
        assertEquals(listOf("b"), dao.forModel("b").map { it.modelId })
        assertTrue(dao.forModel("a").isEmpty())
    }

    private fun piece(noteId: Long, model: String) = ChunkEntity(noteId = noteId, text = "t", vector = ByteArray(0), modelId = model)
}
