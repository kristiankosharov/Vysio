package com.vysio.domain.usecase

import com.vysio.data.model.Note
import com.vysio.domain.model.NoteDraft
import com.vysio.domain.model.applyTo
import com.vysio.data.repository.NoteRepository
import javax.inject.Inject

/** Applies the user's review edits to what Gemini read, then stores the note. */
class SaveNoteUseCase @Inject constructor(private val notes: NoteRepository) {
    suspend operator fun invoke(original: Note, draft: NoteDraft): Long =
        notes.insert(draft.applyTo(original, now = System.currentTimeMillis()))
}
