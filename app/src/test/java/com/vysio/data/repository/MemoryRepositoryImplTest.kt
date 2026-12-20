package com.vysio.data.repository

import com.vysio.testing.FakePrefs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MemoryRepositoryImplTest {
    @Test fun keepsTheNewest20AndAFactOnlyOnce() = runTest {
        val prefs = FakePrefs()
        val memory = MemoryRepositoryImpl(prefs)
        (1..22).forEach { memory.add("fact $it") }
        memory.add("fact 5") // already gone: comes back as the newest
        memory.add("fact 10") // still there: moves to the end, not twice

        val facts = memory.facts()
        assertEquals(20, facts.size)
        assertEquals(listOf("fact 5", "fact 10"), facts.takeLast(2))
        assertEquals(1, facts.count { it == "fact 10" })
        assertEquals(facts, memory.observe().first())
        assertEquals(facts, MemoryRepositoryImpl(prefs).facts()) // saved, so a new start reads them back
    }

    @Test fun forgetsOneOrAll() {
        val memory = MemoryRepositoryImpl(FakePrefs("facts" to """["likes mornings","has a cat"]"""))
        memory.forget("likes mornings")
        assertEquals(listOf("has a cat"), memory.facts())
        memory.forgetAll()
        assertEquals(emptyList<String>(), memory.facts())
    }

    @Test fun aBrokenValueReadsAsNoFacts() {
        assertEquals(emptyList<String>(), MemoryRepositoryImpl(FakePrefs("facts" to "not json")).facts())
        assertEquals(listOf("ok"), MemoryRepositoryImpl(FakePrefs("facts" to """["ok", {"x":1}]""")).facts())
    }
}
