package com.vysio.data.ai

import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import com.vysio.data.model.PhotoReading
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Gemini's JSON → a domain note. A date that isn't real is dropped, and so is an amount of zero or less. */
fun parseNote(json: String, photoPath: String?): PhotoReading {
    val o = JSONObject(json)
    if (!o.getBoolean("readable") || o.getString("text").isBlank()) return PhotoReading.Unreadable
    // isNull first: optString() would turn a JSON null into the text "null".
    val date = if (o.isNull("date")) null else o.getString("date")
    val amount = if (o.isNull("amount")) null else o.getDouble("amount")
    val note = Note(
        kind = NoteKind.fromWire(o.getString("kind")),
        title = o.getString("title").ifBlank { "Untitled" },
        text = o.getString("text"),
        date = date?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        amount = amount?.takeIf { it > 0 },
        todos = o.getJSONArray("todos").strings().filter { it.isNotBlank() },
        photoPath = photoPath,
    )
    return PhotoReading.Read(note, o.getJSONArray("unsure").strings())
}

fun JSONArray.strings(): List<String> = List(length()) { getString(it) }
