package com.vysio.ui.memory

import androidx.appstate.transform.testing.transformTest
import com.vysio.domain.usecase.ManageMemoryUseCase
import com.vysio.testing.FakeMemory
import org.junit.Assert.assertEquals
import org.junit.Test

class MemoryViewModelTest {
    @Test fun listsTheFactsAndForgetsOneOrAll() = transformTest {
        val memory = FakeMemory("prefers reminders at 8 am", "has a cat")
        val vm = MemoryViewModel(ManageMemoryUseCase(memory), stateDispatcher = testDispatcher, scope = backgroundScope)
        advanceUntilIdle(); advance()
        assertEquals(MemoryState(listOf("prefers reminders at 8 am", "has a cat")), vm.state.value)

        vm.forget("has a cat")
        advanceUntilIdle(); advance()
        assertEquals(listOf("prefers reminders at 8 am"), vm.state.value.facts)

        vm.forgetAll()
        advanceUntilIdle(); advance()
        assertEquals(emptyList<String>(), vm.state.value.facts)
    }
}
