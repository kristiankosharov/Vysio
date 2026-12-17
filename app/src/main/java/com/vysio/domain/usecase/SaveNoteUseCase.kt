package com.vysio.domain.usecase

import com.vysio.data.index.IndexScheduler
import com.vysio.data.model.Note
import com.vysio.domain.model.NoteDraft
import com.vysio.domain.model.applyTo
import com.vysio.data.repository.NoteRepository
import javax.inject.Inject

/** Applies the user's review edits to what Gemini read, stores the note, then indexes it for search. */
class SaveNoteUseCase @Inject constructor(
    private val notes: NoteRepository,
    private val index: IndexScheduler,
) {
    suspend operator fun invoke(original: Note, draft: NoteDraft): Long =
        notes.insert(draft.applyTo(original, now = System.currentTimeMillis()))
            .also { index.indexSoon() }
}
