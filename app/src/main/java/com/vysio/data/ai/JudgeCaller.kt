package com.vysio.data.ai

/** Sends one prompt to [model] with [instruction] as its rules, and returns the JSON text. */
fun interface JudgeCaller {
    suspend fun call(model: String, instruction: String, prompt: String): String
}
