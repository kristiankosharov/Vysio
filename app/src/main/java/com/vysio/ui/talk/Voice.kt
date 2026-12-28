package com.vysio.ui.talk

import com.androidengineers.agent_quickstart_android.data.sharedHttpClient
import com.vysio.data.model.ToolCall
import com.vysio.domain.tools.ToolRunner
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * Runs the tools a cloud agent asks for, on this phone, with your Day 19 rules.
 * [onRan] gets every call and the result sent back, for the "what happened" list.
 */
class PhoneBridge(
    private val server: String,
    private val runner: ToolRunner,
    private val onRan: (ToolCall, JsonObject) -> Unit = { _, _ -> },
) {
    private val http = sharedHttpClient.newBuilder().readTimeout(40, TimeUnit.SECONDS).build() // same threads and connections

    suspend fun serve(channel: String) {
        val base = "$server/v1/phone/$channel"
        while (currentCoroutineContext().isActive) {
            try {
                val call = http.ask(Request.Builder().url("$base/next").build()) ?: continue
                val id = call["id"]!!.jsonPrimitive.content
                val toolCall = ToolCall(call["name"]!!.jsonPrimitive.content, call["args"]!!.jsonObject, id)
                // One at a time, and never after the agent has given up waiting.
                val result = withTimeoutOrNull(call["msLeft"]!!.jsonPrimitive.long) {
                    runner.run(toolCall)
                } ?: buildJsonObject { put("error", "The user didn't answer in time. Nothing was changed.") }
                onRan(toolCall, result)
                val body = buildJsonObject { put("id", id); put("result", runner.forModel(toolCall, result)) }.toString()
                http.ask(Request.Builder().url("$base/result").post(body.toRequestBody(JSON)).build())
            } catch (e: IOException) {
                delay(2_000) // no network or the server restarted: try again
            }
        }
    }

    private companion object { val JSON = "application/json".toMediaType() }
}

/** Returns the JSON, or null when there is nothing (204). Cancelling stops the request. */
private suspend fun OkHttpClient.ask(request: Request): JsonObject? = suspendCancellableCoroutine { wait ->
    val call = newCall(request)
    wait.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) = wait.resumeWithException(e)
        override fun onResponse(call: Call, response: Response) = try {
            val json = response.use {
                if (!it.isSuccessful) throw IOException("Server said ${it.code}")
                if (it.code == 204) null else Json.parseToJsonElement(it.body!!.string()).jsonObject
            }
            wait.resume(json)
        } catch (e: Exception) {
            wait.resumeWithException(if (e is IOException) e else IOException(e))
        }
    })
}
