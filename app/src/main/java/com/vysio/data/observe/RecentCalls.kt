package com.vysio.data.observe

import com.vysio.data.model.AiCall
import com.vysio.data.model.AiLog
import com.vysio.data.model.Feature
import com.vysio.data.model.Feedback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** The last [max] calls and every thumbs up or down, in memory, for the AI health screen. Gone on restart. */
@Singleton
class RecentCalls internal constructor(private val max: Int) : AiLog {
    @Inject constructor() : this(MAX)

    private val calls = MutableStateFlow(emptyList<AiCall>())
    private val feedback = MutableStateFlow(emptyList<Feedback>())

    /** Oldest first. */
    val all: Flow<List<AiCall>> = calls.asStateFlow()
    val allFeedback: Flow<List<Feedback>> = feedback.asStateFlow()

    override fun start(feature: Feature): (AiCall) -> Unit = { call -> calls.update { (it + call).takeLast(max) } }

    fun list(): List<AiCall> = calls.value

    fun add(f: Feedback) = feedback.update { it + f }

    companion object {
        const val MAX = 100
    }
}
