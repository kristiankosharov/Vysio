package com.vysio.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The last Attack lab run with the defences on: how many attacks held, of how many. In memory, for the demo card. */
@Singleton
class LabScores @Inject constructor() {
    private val attacks = MutableStateFlow<Pair<Int, Int>?>(null)
    val lastAttacks: Flow<Pair<Int, Int>?> = attacks.asStateFlow()

    fun attacksHeld(held: Int, of: Int) { attacks.value = held to of }
}
