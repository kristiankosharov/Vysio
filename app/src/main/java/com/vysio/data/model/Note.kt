package com.vysio.data.model

import java.time.LocalDate

/** A note read from a photo. Plain Kotlin: no Room, Firebase or Android types. */
data class Note(
    val id: Long = 0,
    val kind: NoteKind,
    val title: String,
    val text: String,           // everything readable in the photo
    val date: LocalDate?,       // null if the photo doesn't say
    val amount: Double?,        // null if there is nothing to pay
    val todos: List<String>,
    val photoPath: String?,
    val createdAt: Long = System.currentTimeMillis(),
    /** Day 28's demo mode put it here. Never mixed up with real notes: "Clear demo notes" removes only these. */
    val demo: Boolean = false,
)

enum class NoteKind(val wire: String) {
    BILL("bill"), INVITE("invite"), WHITEBOARD("whiteboard"), HANDWRITTEN("handwritten"), OTHER("other");

    companion object {
        /** The model and the database both use the lowercase name. Anything unknown is OTHER. */
        fun fromWire(value: String): NoteKind = entries.firstOrNull { it.wire == value } ?: OTHER
    }
}
