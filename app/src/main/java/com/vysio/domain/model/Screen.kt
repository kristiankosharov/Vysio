package com.vysio.domain.model

import java.time.LocalDate

/**
 * The only pieces the model can use (Day 27). It picks and fills them; it can't invent new ones.
 * Every fact on a block (an amount, a date, a title) is copied from the note in Room, never from the model.
 */
sealed interface Block {
    data class Heading(val text: String) : Block
    data class Line(val text: String) : Block
    data class Bill(val noteId: Long, val label: String, val amount: Double, val due: LocalDate?) : Block
    data class Checklist(val title: String, val items: List<String>) : Block
    data class NoteLink(val noteId: Long, val label: String) : Block
    /** Vysio's own block: days left until a note's date. [days] 0 is today. */
    data class Countdown(val noteId: Long, val label: String, val date: LocalDate, val days: Long) : Block
    /** A button. Its label and its job come from [kind] and the note, never from the model's words. */
    data class Action(val kind: ActionKind, val noteId: Long, val label: String) : Block
}

/** Buttons map to Vysio's own code. Anything else the model sends is dropped. */
enum class ActionKind { REMIND_DAY_BEFORE, ADD_TASK }

/** What the parser kept, and how many blocks it threw away. */
data class Screen(val blocks: List<Block>, val dropped: Int)

/** A designed screen, or the plain notes list when the model couldn't help: offline, slow, over budget or garbled. */
sealed interface Designed {
    data class Shown(val screen: Screen) : Designed
    data class Fallback(val why: String) : Designed
}
