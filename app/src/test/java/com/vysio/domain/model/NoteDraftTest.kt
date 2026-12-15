package com.vysio.domain.model

import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteDraftTest {
    private val original = Note(
        id = 0, kind = NoteKind.BILL, title = "Bill", text = "x", date = null,
        amount = 10.0, todos = listOf("Pay"), photoPath = "/p.jpg", createdAt = 1,
    )

    private fun draft(title: String = "Bill", amount: String = "10", todos: String = "Pay") =
        NoteDraft(title, null, amount, todos, " x ")

    @Test fun blankTitleBecomesUntitled() =
        assertEquals("Untitled", draft(title = "  ").applyTo(original, 2).title)

    @Test fun acceptsACommaDecimal() =
        assertEquals(12.5, draft(amount = "12,50").applyTo(original, 2).amount!!, 0.0)

    @Test fun zeroOrGarbageAmountIsNull() {
        assertNull(draft(amount = "0").applyTo(original, 2).amount)
        assertNull(draft(amount = "abc").applyTo(original, 2).amount)
    }

    @Test fun dropsEmptyTodoLinesAndKeepsThePhoto() {
        val note = draft(todos = " Pay \n\n Call ").applyTo(original, 2)
        assertEquals(listOf("Pay", "Call"), note.todos)
        assertEquals("x", note.text)
        assertEquals("/p.jpg", note.photoPath)
        assertEquals(2L, note.createdAt)
    }
}
