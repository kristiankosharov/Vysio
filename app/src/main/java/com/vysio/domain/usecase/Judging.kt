package com.vysio.domain.usecase

import com.vysio.data.model.JudgeReply
import com.vysio.data.model.Note
import com.vysio.domain.model.Agreement
import com.vysio.domain.model.Final
import com.vysio.domain.model.Graded
import com.vysio.domain.model.Judge
import com.vysio.domain.model.Trap
import com.vysio.domain.model.TrapResult
import com.vysio.domain.model.TwoGrades
import com.vysio.domain.model.traps
import kotlinx.coroutines.delay

/** The judge sees every note, so it can check every fact. The answer comes last, as text to grade. */
fun judgePrompt(notes: List<Note>, question: String, answer: String) = buildString {
    appendLine("NOTES")
    notes.forEach { appendLine("- ${it.title} (${it.date ?: "no date"}): ${it.text}") }
    appendLine()
    appendLine("QUESTION")
    appendLine(question)
    appendLine()
    appendLine("ANSWER")
    append(answer)
}

private fun JudgeReply.why() = (this as? JudgeReply.Failed)?.let { "Error: ${it.error}" }
private fun JudgeReply.verdictOrNull() = (this as? JudgeReply.Judged)?.verdict

/** Each trap once, with a pause between calls. [onProgress] gets the trap about to be judged, from 1. */
suspend fun testTheJudge(
    judge: Judge,
    cases: List<Trap> = traps,
    pauseMs: Long = 4_000,
    onProgress: (Int) -> Unit = {},
): List<TrapResult> = cases.mapIndexed { i, trap ->
    onProgress(i + 1)
    val reply = judge(trap.question, trap.answer)
    if (i < cases.lastIndex) delay(pauseMs)
    TrapResult(trap, reply.verdictOrNull(), reply.why())
}

fun agreement(pairs: List<TwoGrades>) = Agreement(
    total = pairs.size,
    same = pairs.count { it.mine == it.judge },
    judgeKinder = pairs.filter { it.judge && !it.mine }.map { it.question }, // it passed what you failed
    judgeHarsher = pairs.filter { !it.judge && it.mine }.map { it.question }, // it failed what you passed
)

/**
 * The judge only sees answers that passed the word checks: a refusal or a failed answer has nothing more
 * to tell. [onProgress] gets how many have been judged so far, out of those.
 */
suspend fun judgeExam(
    results: List<Graded>,
    judge: Judge,
    pauseMs: Long = 4_000,
    onProgress: (Int) -> Unit = {},
): List<Final> {
    var judged = 0
    return results.map { g ->
        if (!g.answered || !g.passed) Final(g, null)
        else {
            if (judged > 0) delay(pauseMs)
            val reply = judge(g.case.question, g.reply)
            onProgress(++judged)
            Final(g, reply.verdictOrNull(), reply.why())
        }
    }
}

/** The run as Logcat lines: both scores, then the answers the words passed and the judge didn't. */
fun judgeLines(finals: List<Final>): List<String> = buildList {
    add("Word checks only: ${finals.count { it.graded.passed }}/${finals.size}")
    add("Word checks + judge: ${finals.count { it.passed }}/${finals.size}")
    finals.filter { it.graded.passed && !it.passed }.forEach {
        add("CAUGHT ${it.graded.case.question}: ${it.verdict?.reason ?: it.error}")
    }
}
