package com.vysio.ui.health

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.AiCall
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import com.vysio.data.model.Outcome
import com.vysio.data.observe.RecentCalls
import com.vysio.data.repository.AiHealthRepositoryImpl
import com.vysio.domain.usecase.AiHealthUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HealthViewModelTest {
    private val recent = RecentCalls(100)
    private val use = AiHealthUseCase(AiHealthRepositoryImpl(recent, null))

    private fun TransformTestScope.newViewModel() = HealthViewModel(use, testDispatcher, backgroundScope)
    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    @Test fun liveNumbersAndAFeatureFilter() = transformTest {
        val vm = newViewModel()
        recent.start(Feature.SNAP)(AiCall(Feature.SNAP, "m", 4_000, Outcome.ERROR, error = "IOException"))
        recent.start(Feature.AGENT)(AiCall(Feature.AGENT, "m", 800, Outcome.OK))
        use.send(Feedback(Feature.AGENT, true))
        settle()
        assertEquals(2, vm.state.value.report.overall.calls)
        assertEquals(1, vm.state.value.report.feedback.up)

        vm.filter(Feature.SNAP)
        settle()
        assertEquals(Feature.SNAP, vm.state.value.filter)
        assertEquals(1.0, vm.state.value.report.shownHealth.failRate, 0.0)
        vm.filter(Feature.SNAP) // again: every feature
        settle()
        assertNull(vm.state.value.filter)
        assertEquals(2, vm.state.value.report.shown.size)
    }
}
