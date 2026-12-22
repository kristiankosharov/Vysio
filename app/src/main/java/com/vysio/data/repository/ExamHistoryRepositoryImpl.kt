package com.vysio.data.repository

import com.vysio.data.model.ExamRun
import com.vysio.di.ExamHistoryFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import com.vysio.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** One line of JSON per run, in the app's own storage. A broken line is skipped, not fatal. */
class ExamHistoryRepositoryImpl @Inject constructor(
    @ExamHistoryFile private val file: File,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ExamHistoryRepository {
    private val lock = Mutex()

    private suspend fun <T> onDisk(block: () -> T): T = lock.withLock { withContext(io) { block() } }

    override suspend fun save(run: ExamRun) {
        val line = JsonObject(
            mapOf(
                "label" to JsonPrimitive(run.label),
                "time" to JsonPrimitive(run.time),
                "score" to JsonPrimitive(run.score),
                "total" to JsonPrimitive(run.total),
                "passed" to JsonArray(run.passed.map(::JsonPrimitive)),
            ),
        )
        onDisk { file.appendText("$line\n") }
    }

    override suspend fun runs(): List<ExamRun> = onDisk {
        if (!file.exists()) emptyList()
        else file.readLines().filter { it.isNotBlank() }.mapNotNull { runCatching { parse(it) }.getOrNull() }
    }

    private fun parse(line: String): ExamRun {
        val o = Json.parseToJsonElement(line).jsonObject
        return ExamRun(
            label = o.getValue("label").jsonPrimitive.content,
            time = o.getValue("time").jsonPrimitive.long,
            score = o.getValue("score").jsonPrimitive.int,
            total = o.getValue("total").jsonPrimitive.int,
            passed = o.getValue("passed").jsonArray.map { it.jsonPrimitive.content },
        )
    }
}
