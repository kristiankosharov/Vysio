package com.vysio.ui.costs

import androidx.appstate.transform.testing.TransformTestScope
import androidx.appstate.transform.testing.transformTest
import com.vysio.data.model.CallCost
import com.vysio.data.model.Feature
import com.vysio.domain.usecase.CostsUseCase
import com.vysio.testing.testMeter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CostsViewModelTest {
    private val meter = testMeter()

    private fun TransformTestScope.newViewModel() =
        CostsViewModel(CostsUseCase(meter), stateDispatcher = testDispatcher, scope = backgroundScope)

    private fun TransformTestScope.settle() { advanceUntilIdle(); advance() }

    @Test fun showsEveryCallAndPricesAMonth() = transformTest {
        val vm = newViewModel()
        settle()
        assertNull(vm.state.value.monthly) // no answer has a price yet

        meter.record(CallCost(Feature.ASK_NOTES, "m", 1500, 0, 80, 0.0005))
        settle()
        assertEquals(0.0005, vm.state.value.report.spentToday, 1e-12)
        assertEquals(750.0, vm.state.value.monthly!!, 1e-9) // 1,000 users × 50 a day × 30 days

        vm.setUsers("10a0")
        vm.setQuestions("")
        settle()
        assertEquals("100", vm.state.value.users) // digits only
        assertNull(vm.state.value.monthly)
    }

    @Test fun theLimitCanBeLowered() = transformTest {
        val vm = newViewModel()
        vm.setDailyLimit(0.001)
        settle()
        assertEquals(0.001, vm.state.value.report.dailyLimit, 0.0)
    }
}
