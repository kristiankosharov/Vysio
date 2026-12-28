package com.vysio.data.mapper

import com.vysio.data.local.NoteEntity
import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import java.time.LocalDate

fun NoteEntity.toDomain() = Note(
    id = id,
    kind = NoteKind.fromWire(kind),
    title = title,
    text = text,
    date = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    amount = amount,
    todos = todos.lines().filter { it.isNotBlank() },
    photoPath = photoPath,
    createdAt = createdAt,
    demo = demo,
)

fun Note.toEntity() = NoteEntity(
    id = id,
    kind = kind.wire,
    title = title,
    text = text,
    date = date?.toString(),
    amount = amount,
    todos = todos.joinToString("\n"),
    photoPath = photoPath,
    createdAt = createdAt,
    demo = demo,
)
