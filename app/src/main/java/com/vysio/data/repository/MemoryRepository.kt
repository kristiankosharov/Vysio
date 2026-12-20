package com.vysio.data.repository

import kotlinx.coroutines.flow.Flow

/** Short facts about the user that the agent may use. Each one was approved by the user. */
interface MemoryRepository {
    fun facts(): List<String>
    fun observe(): Flow<List<String>>
    /** Adds [fact] as the newest; only the newest [MAX_FACTS] are kept. */
    fun add(fact: String)
    fun forget(fact: String)
    fun forgetAll()

    companion object { const val MAX_FACTS = 20 }
}
