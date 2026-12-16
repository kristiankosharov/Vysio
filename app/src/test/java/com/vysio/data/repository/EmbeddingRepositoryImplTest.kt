package com.vysio.data.repository

import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.map
import com.vysio.testing.FakeEmbedder
import com.vysio.testing.FakeEmbedderProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingRepositoryImplTest {

    private val embedder = FakeEmbedder()
    private val provider = FakeEmbedderProvider(embedder)
    private val repository = EmbeddingRepositoryImpl(provider)
    private val folder = "/sdcard/Android/data/com.vysio/files"

    @Test fun similarityGivesOneVectorPerTextInOrder() = runTest {
        val vectors = (repository.forSimilarity(listOf("a bill", "milk")) as EmbeddingOutcome.Done).value
        assertEquals(2, vectors.size)
        assertEquals(listOf("a bill", "milk"), embedder.seen)
    }

    @Test fun queryAndDocumentUseTheirOwnEmbedderCalls() = runTest {
        assertTrue(repository.forQuery("rent") is EmbeddingOutcome.Done)
        assertTrue(repository.forDocument("Rent", "Pay it") is EmbeddingOutcome.Done)
        assertEquals(listOf("rent", "Rent Pay it"), embedder.seen)
    }

    @Test fun theModelIdAndLoadedStateComeFromTheEmbedder() = runTest {
        assertTrue(repository.hasModel())
        assertEquals("fake:1", repository.modelId())
        assertFalse(repository.isModelLoaded)
        repository.forQuery("x")
        assertTrue(repository.isModelLoaded)
        assertEquals(folder, repository.modelFolder)
    }

    @Test fun withoutAModelEveryCallSaysWhereItGoes() = runTest {
        val noModel = EmbeddingRepositoryImpl(FakeEmbedderProvider(null))
        assertFalse(noModel.hasModel())
        assertNull(noModel.modelId())
        assertEquals(EmbeddingOutcome.ModelMissing(folder), noModel.forSimilarity(listOf("a")))
        assertEquals(EmbeddingOutcome.ModelMissing(folder), noModel.forQuery("a"))
        assertEquals(EmbeddingOutcome.ModelMissing(folder), noModel.forDocument("a", "b"))
    }

    @Test fun anEngineErrorBecomesAFailure() = runTest {
        embedder.failWith = IllegalStateException("bad model")
        assertEquals(EmbeddingOutcome.Failed("bad model"), repository.forQuery("a"))
        embedder.failWith = RuntimeException()
        assertEquals(EmbeddingOutcome.Failed("RuntimeException"), repository.forQuery("a"))
    }

    @Test fun cancellationIsNotSwallowed() {
        embedder.failWith = CancellationException("left the screen")
        assertThrows(CancellationException::class.java) { runBlocking { repository.forQuery("a") } }
    }

    @Test fun mapOnlyTouchesDoneValues() {
        assertEquals(EmbeddingOutcome.Done(2), EmbeddingOutcome.Done(1).map { it + 1 })
        assertEquals(EmbeddingOutcome.ModelMissing(folder), EmbeddingOutcome.ModelMissing(folder).map { 1 })
        assertEquals(EmbeddingOutcome.Failed("x"), EmbeddingOutcome.Failed("x").map { 1 })
    }
}
