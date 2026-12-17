package com.vysio.data.repository

import com.vysio.data.model.Probe
import com.vysio.testing.FakeProbeDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ProbeRepositoryImplTest {
    private val repo = ProbeRepositoryImpl(FakeProbeDao())

    @Test fun addTrimsListsAndDeletes() = runTest {
        val id = repo.add("  When is the dentist? ", 3)
        repo.add("Power bill?", 1)
        assertEquals(listOf(Probe(id, "When is the dentist?", 3), Probe(2, "Power bill?", 1)), repo.observeAll().first())
        repo.delete(id)
        assertEquals(listOf(Probe(2, "Power bill?", 1)), repo.getAll())
    }
}
