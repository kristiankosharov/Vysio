package com.vysio.data.repository

import com.vysio.data.index.toBytes
import com.vysio.data.local.ChunkEntity
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.testing.FakeChunkDao
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import com.vysio.testing.FakeNoteRepository
import com.vysio.testing.note
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteIndexRepositoryImplTest {

    private val bill = note(1, "Power bill", "Pay the bill by Friday").copy(todos = listOf("Pay it"))
    private val milk = note(2, "Groceries", "Buy milk")
    private val notes = FakeNoteRepository(listOf(bill, milk))
    private val dao = FakeChunkDao()
    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private val index = NoteIndexRepositoryImpl(notes, dao, EmbeddingRepositoryImpl(provider))

    @Test fun addStoresTitleTextAndTodosAsDocumentVectors() = runTest {
        assertEquals(EmbeddingOutcome.Done(1), index.add(bill))
        val row = dao.rows.single()
        assertEquals("Power bill\nPay the bill by Friday\nPay it", row.text)
        assertEquals("fake:1", row.modelId)
        assertTrue(embedder.seen.single().startsWith("Power bill Power bill")) // forDocument(title, piece)
    }

    @Test fun addReplacesTheOldPieces() = runTest {
        index.add(bill)
        index.add(bill.copy(text = "New text"))
        assertEquals(listOf("Power bill\nNew text\nPay it"), dao.rows.map { it.text })
    }

    @Test fun catchUpIndexesOnlyNewNotesAndCanRunAgain() = runTest {
        index.add(bill)
        embedder.seen.clear()
        assertEquals(EmbeddingOutcome.Done(1), index.catchUp())
        assertEquals(1, embedder.seen.size) // only the milk note
        assertEquals(EmbeddingOutcome.Done(0), index.catchUp())
        assertEquals(setOf(1L, 2L), dao.rows.map { it.noteId }.toSet())
    }

    @Test fun aNewModelThrowsTheOldVectorsAway() = runTest {
        dao.insert(listOf(ChunkEntity(noteId = 1, text = "old", vector = floatArrayOf(1f).toBytes(), modelId = "old:1")))
        index.catchUp()
        assertTrue(dao.rows.none { it.modelId == "old:1" })
        assertEquals(2, dao.rows.size)
    }

    @Test fun chunksAreTheCurrentModelsOnlyAsFloats() = runTest {
        dao.insert(listOf(ChunkEntity(noteId = 9, text = "old", vector = floatArrayOf(1f).toBytes(), modelId = "old:1")))
        index.add(bill)
        val chunks = index.chunks()
        assertEquals(listOf(1L), chunks.map { it.noteId })
        assertEquals(5, chunks.single().vector.size)
    }

    @Test fun noModelMeansNothingIsIndexed() = runTest {
        provider.embedder = null
        assertTrue(index.add(bill) is EmbeddingOutcome.ModelMissing)
        assertTrue(index.catchUp() is EmbeddingOutcome.ModelMissing)
        assertEquals(emptyList<Any>(), index.chunks())
        assertTrue(dao.rows.isEmpty())
    }

    @Test fun aFailureStopsAndKeepsTheOldPieces() = runTest {
        index.add(bill)
        embedder.failWith = IllegalStateException("bad model")
        assertEquals(EmbeddingOutcome.Failed("bad model"), index.add(bill.copy(text = "New")))
        assertEquals(EmbeddingOutcome.Failed("bad model"), index.catchUp())
        assertEquals(listOf(1L), dao.rows.map { it.noteId })
    }
}
