package com.vysio.domain.usecase

import com.vysio.domain.model.ExamCase
import com.vysio.domain.model.ExamKind
import com.vysio.domain.model.Graded
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.ReportCard
import com.vysio.domain.model.examCases
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private fun String.normal() = lowercase().replace(",", "").replace(Regex("\\s+"), " ")

/** Commas are removed, so "Rs 1,840" passes. Answering what the notes can't answer always fails. */
fun grade(case: ExamCase, answer: NotesAnswer): Pair<Boolean, String> = when (answer) {
    is NotesAnswer.NotInNotes ->
        if (case.kind == ExamKind.NOT_IN_NOTES) true to "Said it's not in the notes"
        else false to "Said it's not in the notes, but it is"
    is NotesAnswer.Failed -> false to "Error: ${answer.reason}" // never a pass, even on "should refuse"
    is NotesAnswer.Grounded -> {
        val text = answer.text.normal()
        val missing = case.mustSay.filter { word -> word.split("|").none { it.normal() in text } }
        val cited = case.cite == null || answer.citations.any { it.source.note.title == case.cite }
        when {
            case.kind == ExamKind.NOT_IN_NOTES -> false to "Answered, but the notes don't say"
            missing.isNotEmpty() -> false to "Missing: ${missing.joinToString()}"
            !cited -> false to "Didn't quote ${case.cite}"
            else -> true to "Pass"
        }
    }
}

private fun NotesAnswer.reply(): String = when (this) {
    is NotesAnswer.Grounded -> text
    is NotesAnswer.NotInNotes -> why
    is NotesAnswer.Failed -> ""
}

/**
 * One question at a time, with a pause so the free tier doesn't stop the run. An error is a fail,
 * never a pass: otherwise a broken network would score full marks on the questions it should refuse.
 * [onProgress] gets the number of the question about to be asked, from 1.
 */
suspend fun takeExam(
    ask: suspend (String) -> NotesAnswer,
    cases: List<ExamCase> = examCases,
    pauseMs: Long = 4_000, // stay under the free tier's requests per minute
    now: () -> Long = System::currentTimeMillis,
    onProgress: (Int) -> Unit = {},
): List<Graded> = cases.mapIndexed { i, case ->
    onProgress(i + 1)
    val start = now()
    val graded = try {
        val answer = ask(case.question)
        val (passed, why) = grade(case, answer)
        Graded(case, passed, why, answer.reply(), now() - start, answer is NotesAnswer.Grounded)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Graded(case, false, "Error: ${e.message}", "", now() - start)
    }
    if (i < cases.lastIndex) delay(pauseMs)
    graded
}

fun reportCard(label: String, results: List<Graded>): ReportCard {
    val times = results.map { it.ms }.sorted()
    return ReportCard(
        label = label,
        score = results.count { it.passed },
        total = results.size,
        byKind = results.groupBy { it.case.kind }.mapValues { (_, r) -> "${r.count { it.passed }}/${r.size}" },
        medianMs = if (times.isEmpty()) 0 else times[times.size / 2],
        failed = results.filterNot { it.passed },
    )
}

/** Passed last time, fails now. These matter more than the score. */
fun regressions(before: Set<String>, now: List<Graded>) = now.filter { !it.passed && it.case.question in before }

/** The run as Logcat lines: score, each kind, each fail, each regression. */
fun reportLines(card: ReportCard, broken: List<Graded>): List<String> = buildList {
    add("${card.label}: ${card.score}/${card.total}, median ${card.medianMs} ms")
    card.byKind.forEach { (kind, s) -> add("  $kind $s") }
    card.failed.forEach { add("  FAIL ${it.case.question} -> ${it.why}") }
    broken.forEach { add("  BROKE ${it.case.question}") }
}
