package com.vysio.domain.usecase

import com.vysio.data.model.Note
import com.vysio.data.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveNotesUseCase @Inject constructor(private val notes: NoteRepository) {
    operator fun invoke(): Flow<List<Note>> = notes.observeAll()
}
