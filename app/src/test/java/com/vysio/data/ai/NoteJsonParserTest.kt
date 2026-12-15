package com.vysio.data.ai

import com.vysio.data.mapper.toDomain
import com.vysio.data.mapper.toEntity
import com.vysio.data.model.NoteKind
import com.vysio.data.model.PhotoReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NoteJsonParserTest {

    private fun json(
        readable: Boolean = true,
        kind: String = "bill",
        text: String = "Electricity bill. Total 42.50. Due 2026-12-18",
        date: String = "\"2026-12-18\"",
        amount: String = "42.5",
        todos: String = "[\"Pay the bill\"]",
        unsure: String = "[]",
    ) = """{"readable":$readable,"kind":"$kind","title":"Electricity","text":"$text",
        "date":$date,"amount":$amount,"todos":$todos,"unsure":$unsure}"""

    private fun read(json: String) = parseNote(json, "/p.jpg") as PhotoReading.Read

    @Test fun readsAGoodBill() {
        val r = read(json(unsure = "[\"42.50\"]"))
        assertEquals(NoteKind.BILL, r.note.kind)
        assertEquals(LocalDate.of(2026, 12, 18), r.note.date)
        assertEquals(42.5, r.note.amount!!, 0.0)
        assertEquals(listOf("Pay the bill"), r.note.todos)
        assertEquals("/p.jpg", r.note.photoPath)
        assertEquals(listOf("42.50"), r.unsure)
    }

    @Test fun jsonNullStaysNullNotTheTextNull() {
        val r = read(json(date = "null", amount = "null"))
        assertNull(r.note.date)
        assertNull(r.note.amount)
    }

    @Test fun dropsAFakeDateAndAZeroAmount() {
        val r = read(json(date = "\"2026-02-31\"", amount = "0"))
        assertNull(r.note.date)
        assertNull(r.note.amount)
    }

    @Test fun unknownKindIsOther() {
        assertEquals(NoteKind.OTHER, read(json(kind = "receipt")).note.kind)
    }

    @Test fun unreadableWhenTheModelSaysSo() {
        assertTrue(parseNote(json(readable = false), null) is PhotoReading.Unreadable)
    }

    @Test fun unreadableWhenThereIsNoText() {
        assertTrue(parseNote(json(text = "  "), null) is PhotoReading.Unreadable)
    }

    @Test fun survivesTheRoundTripThroughTheTable() {
        val note = read(json()).note
        val entity = note.toEntity()
        assertEquals("bill", entity.kind)
        assertEquals("2026-12-18", entity.date)
        assertEquals("Pay the bill", entity.todos)
        assertEquals(note, entity.toDomain())
    }
}
