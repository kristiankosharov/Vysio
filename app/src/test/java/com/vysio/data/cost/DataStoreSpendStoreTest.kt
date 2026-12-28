package com.vysio.data.cost

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.vysio.data.model.DaySpend
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class DataStoreSpendStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    /** The app's life: a new DataStore on the same file each time. */
    private suspend fun <T> appRun(block: suspend (SpendStore) -> T): T {
        val job = Job()
        val data = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { File(tmp.root, "spend.preferences_pb") }
        return block(DataStoreSpendStore(data)).also { job.cancelAndJoin() }
    }

    @Test fun addsUpADaySurvivesARestartAndStartsANewDayFromZero() = runTest {
        appRun { assertNull(it.load()); it.add("2026-12-28", 0.25); it.add("2026-12-28", 0.5) }
        appRun { assertEquals(DaySpend("2026-12-28", 0.75), it.load()); it.add("2026-12-29", 0.125) }
        appRun { assertEquals(DaySpend("2026-12-29", 0.125), it.load()) }
    }

    @Test fun aDiskErrorNeverStopsTheAnswer() = runTest {
        val broken = mockk<DataStore<Preferences>> {
            every { data } returns flow { throw IOException("disk") }
            coEvery { updateData(any()) } throws IOException("disk")
        }
        val store = DataStoreSpendStore(broken)
        store.add("2026-12-28", 1.0)
        assertNull(store.load())
    }
}
