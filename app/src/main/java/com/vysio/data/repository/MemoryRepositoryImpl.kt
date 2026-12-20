package com.vysio.data.repository

import android.content.SharedPreferences
import com.vysio.data.repository.MemoryRepository.Companion.MAX_FACTS
import com.vysio.di.MemoryPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import javax.inject.Inject

/** The facts as one JSON list in SharedPreferences; a broken value reads as no facts. */
class MemoryRepositoryImpl @Inject constructor(@MemoryPrefs private val prefs: SharedPreferences) : MemoryRepository {
    private val state = MutableStateFlow(load())

    override fun facts(): List<String> = state.value
    override fun observe(): Flow<List<String>> = state

    @Synchronized override fun add(fact: String) = save((facts() - fact + fact).takeLast(MAX_FACTS))
    @Synchronized override fun forget(fact: String) = save(facts() - fact)
    @Synchronized override fun forgetAll() = save(emptyList())

    private fun load(): List<String> = runCatching {
        Json.parseToJsonElement(prefs.getString(KEY, null) ?: "[]").jsonArray.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    }.getOrDefault(emptyList())

    private fun save(facts: List<String>) {
        prefs.edit().putString(KEY, JsonArray(facts.map(::JsonPrimitive)).toString()).apply()
        state.value = facts
    }

    private companion object { const val KEY = "facts" }
}
