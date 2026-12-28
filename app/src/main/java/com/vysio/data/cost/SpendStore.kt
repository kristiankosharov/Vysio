package com.vysio.data.cost

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.vysio.data.model.DaySpend
import kotlinx.coroutines.flow.first
import java.io.IOException
import javax.inject.Inject

/** What the user's features spent today, kept on disk: closing the app doesn't give the budget back. */
interface SpendStore {
    /** The last day anything was spent, or null. */
    suspend fun load(): DaySpend?
    /** Adds to [day]'s total. A new day starts from zero. */
    suspend fun add(day: String, eur: Double)
}

/** One day and one number in DataStore. A disk error is logged and the call goes on: the meter still counts in memory. */
class DataStoreSpendStore @Inject constructor(private val data: DataStore<Preferences>) : SpendStore {
    override suspend fun load(): DaySpend? = try {
        val saved = data.data.first()
        saved[DAY]?.let { DaySpend(it, saved[EUR] ?: 0.0) }
    } catch (e: IOException) {
        warn(e)
        null
    }

    override suspend fun add(day: String, eur: Double) {
        try {
            data.edit { p ->
                p[EUR] = eur + if (p[DAY] == day) p[EUR] ?: 0.0 else 0.0
                p[DAY] = day
            }
        } catch (e: IOException) {
            warn(e)
        }
    }

    private fun warn(e: IOException) { Log.w("Cost", "Spend not on disk: ${e.javaClass.simpleName}") }

    private companion object {
        val DAY = stringPreferencesKey("day")
        val EUR = doublePreferencesKey("eur")
    }
}
