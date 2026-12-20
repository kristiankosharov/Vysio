package com.vysio.data.model

import java.time.LocalDate

/** One thing on the user's to-do list. Plain Kotlin, like [Note]. */
data class Task(
    val id: Long = 0,
    val title: String,
    val due: LocalDate?, // null: no due date
    val done: Boolean = false,
)
