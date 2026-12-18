package com.vysio.domain.usecase

import com.vysio.data.model.ModelAnswer
import com.vysio.domain.model.Citation
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.Source

/**
 * A piece goes to Gemini only if its meaning score reaches this, or two of the question's words are in it.
 * Measured with AskNotesExperiment (question → note piece, EmbeddingGemma): questions the notes answer
 * scored 0.70–0.76, tempting ones 0.60–0.69, "capital of France" 0.54. The course's 0.35 let everything
 * through; 0.62 sits between the general question and the lowest real answer.
 */
const val MIN_SCORE = 0.62f

/** Two question words in a piece let it through even with a low meaning score: names and numbers. */
const val MIN_WORDS = 2

/** Lowercase, and every run of punctuation or spaces becomes one space: "Rs. 1,840" → "rs 1 840". */
fun String.plain(): String = lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ").trim()

/** Sources first, question last: the model reads what it may use before it reads what to do. */
fun buildPrompt(question: String, sources: List<Source>): String = buildString {
    appendLine("SOURCES")
    for (s in sources) {
        appendLine("[${s.number}] ${s.note.title} (${s.note.date ?: "no date"})")
        appendLine(s.text)
        appendLine()
    }
    appendLine("QUESTION")
    append(question)
}

/** A citation survives only if its source exists and its words are really there. No citation left, no answer. */
fun checkAnswer(reply: ModelAnswer, sources: List<Source>): NotesAnswer {
    if (!reply.found) return NotesAnswer.NotInNotes("Your notes don't answer this.")
    val real = reply.citations.mapNotNull { c ->
        val source = sources.find { it.number == c.source } ?: return@mapNotNull null
        val quote = c.quote.plain()
        val haystack = "${source.note.title} ${source.note.date ?: ""} ${source.text}".plain()
        if (quote.isNotEmpty() && quote in haystack) Citation(source, c.quote) else null
    }
    return if (real.isEmpty()) NotesAnswer.NotInNotes("The answer had no source I could check.")
    else NotesAnswer.Grounded(reply.answer, real)
}

/**
 * Where [quote] is in [text], matched the same loose way as [checkAnswer]: case, punctuation and spacing
 * don't count. The range is in [text]'s own characters, so the screen can highlight it. Null if it isn't there.
 */
fun findQuote(text: String, quote: String): IntRange? {
    val wanted = quote.plain()
    if (wanted.isEmpty()) return null
    // The plain form of text, and for each of its characters the index it came from.
    val plain = StringBuilder()
    val from = ArrayList<Int>()
    var gap = false
    text.forEachIndexed { i, ch ->
        if (ch.isWordChar()) {
            if (gap && plain.isNotEmpty()) { plain.append(' '); from.add(i) }
            gap = false
            plain.append(ch.lowercaseChar()); from.add(i)
        } else gap = true
    }
    val at = plain.indexOf(wanted)
    if (at < 0) return null
    return from[at]..from[at + wanted.length - 1]
}

private val marks = setOf(Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK).map { it.toInt() }

/** Letters, digits and the marks some scripts (Devanagari, Cyrillic accents) put on them, as plain() keeps. */
private fun Char.isWordChar() = isLetterOrDigit() || Character.getType(this) in marks
