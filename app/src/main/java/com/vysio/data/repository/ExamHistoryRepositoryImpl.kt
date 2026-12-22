package com.vysio.data.repository

import com.vysio.data.model.ExamAnswer
import com.vysio.data.model.ExamRun
import kotlinx.serialization.json.boolean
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

/**
 * One line of JSON per run, in the app's own storage. A broken line is skipped, not fatal.
 * The last run's answers go in a second file next to it, one line each.
 */
class ExamHistoryRepositoryImpl @Inject constructor(
    @ExamHistoryFile private val file: File,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ExamHistoryRepository {
    private val lock = Mutex()
    private val answersFile get() = File(file.parentFile, "exam-last-run.jsonl")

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

    override suspend fun saveAnswers(answers: List<ExamAnswer>) {
        val text = answers.joinToString("") { a ->
            JsonObject(
                mapOf(
                    "question" to JsonPrimitive(a.question),
                    "reply" to JsonPrimitive(a.reply),
                    "answered" to JsonPrimitive(a.answered),
                    "passed" to JsonPrimitive(a.passed),
                    "why" to JsonPrimitive(a.why),
                ),
            ).toString() + "\n"
        }
        onDisk { answersFile.writeText(text) }
    }

    override suspend fun lastAnswers(): List<ExamAnswer> = onDisk {
        if (!answersFile.exists()) emptyList()
        else answersFile.readLines().filter { it.isNotBlank() }.mapNotNull { line ->
            runCatching {
                val o = Json.parseToJsonElement(line).jsonObject
                ExamAnswer(
                    question = o.getValue("question").jsonPrimitive.content,
                    reply = o.getValue("reply").jsonPrimitive.content,
                    answered = o.getValue("answered").jsonPrimitive.boolean,
                    passed = o.getValue("passed").jsonPrimitive.boolean,
                    why = o.getValue("why").jsonPrimitive.content,
                )
            }.getOrNull()
        }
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
