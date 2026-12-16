package com.vysio.domain.usecase

import com.vysio.data.model.Note
import com.vysio.data.repository.NoteRepository
import javax.inject.Inject

class GetNoteUseCase @Inject constructor(private val notes: NoteRepository) {
    suspend operator fun invoke(id: Long): Note? = notes.getById(id)
}
