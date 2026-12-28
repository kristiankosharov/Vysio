package com.vysio.domain.tools

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** The tool waits here until the user taps Allow or Don't allow. */
class ApprovalGate {
    /** [tool] lets the screen ask for what the tool needs, like notifications for a reminder. */
    class Request(val text: String, val tool: String, val answer: CompletableDeferred<Boolean>)

    private val _pending = MutableStateFlow<Request?>(null)
    val pending: StateFlow<Request?> = _pending

    /** One card at a time: a new request replaces the one waiting, which counts as a no. */
    suspend fun ask(text: String, tool: String): Boolean {
        val request = Request(text, tool, CompletableDeferred())
        _pending.getAndUpdate { request }?.answer?.complete(false)
        try { return request.answer.await() } finally { _pending.compareAndSet(request, null) } // never a newer one
    }
}
