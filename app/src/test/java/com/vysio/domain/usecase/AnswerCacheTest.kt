package com.vysio.domain.usecase

import com.vysio.domain.model.NotesAnswer
import com.vysio.testing.note
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnswerCacheTest {
    // "rent" questions point one way, everything else another.
    private val vectors = mapOf(
        "How much is the rent?" to floatArrayOf(1f, 0f),
        "rent amount?" to floatArrayOf(0.99f, 0.1f),
        "When is the dentist?" to floatArrayOf(0f, 1f),
    )
    private val cache = AnswerCache(embed = { vectors[it] }, max = 2)
    private val rent = NotesAnswer.Grounded("€900.", emptyList())

    @Test fun theSameMeaningIsAnsweredForFree() = runTest {
        cache.put("How much is the rent?", 1, rent)
        assertEquals(rent, cache.get("rent amount?", 1))
        assertNull(cache.get("When is the dentist?", 1))
    }

    @Test fun aNewNoteMeansANewVersionAndNoOldAnswer() = runTest {
        cache.put("How much is the rent?", 1, rent)
        assertNull(cache.get("rent amount?", 2))
    }

    @Test fun notInYourNotesIsNeverKept() = runTest {
        cache.put("How much is the rent?", 1, NotesAnswer.NotInNotes("No note is close to this question."))
        assertNull(cache.get("How much is the rent?", 1))
    }

    @Test fun theOldestAnswerGoesFirstAndUnembeddableQuestionsMiss() = runTest {
        cache.put("How much is the rent?", 1, rent)
        cache.put("When is the dentist?", 1, NotesAnswer.Grounded("Friday.", emptyList()))
        cache.put("When is the dentist?", 1, NotesAnswer.Grounded("Friday at 5.", emptyList()))
        assertNull(cache.get("rent amount?", 1)) // pushed out: max is 2
        assertNull(cache.get("Wi-Fi password?", 1)) // no vector: Gemini is asked as before
    }

    @Test fun theNotesVersionChangesWhenANoteIsAdded() {
        val a = note(1, "Rent").copy(createdAt = 100)
        val b = note(2, "Dentist").copy(createdAt = 200)
        assertEquals(notesVersion(listOf(a)), notesVersion(listOf(a)))
        assertNotEquals(notesVersion(listOf(a)), notesVersion(listOf(b, a)))
        assertEquals(0L, notesVersion(emptyList()))
    }
}
