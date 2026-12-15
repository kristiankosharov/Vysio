package com.vysio.domain.model

import com.vysio.data.model.Note
import java.time.LocalDate

/** The review form as the user left it. [amount] and [todos] are raw text. */
data class NoteDraft(
    val title: String,
    val date: LocalDate?,
    val amount: String,
    val todos: String,
    val text: String,
)

/** Same rules as the parser: no blank title, no zero or negative amount, no empty to-dos. */
fun NoteDraft.applyTo(original: Note, now: Long): Note = original.copy(
    title = title.trim().ifBlank { "Untitled" },
    date = date,
    amount = amount.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 },
    todos = todos.lines().map { it.trim() }.filter { it.isNotEmpty() },
    text = text.trim(),
    createdAt = now,
)
