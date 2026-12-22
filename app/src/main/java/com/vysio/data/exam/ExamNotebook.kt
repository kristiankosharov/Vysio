package com.vysio.data.exam

import com.vysio.data.local.ChunkDao
import com.vysio.data.local.ChunkEntity
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.data.repository.NoteIndexRepository
import com.vysio.data.repository.NoteIndexRepositoryImpl
import com.vysio.data.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

private fun note(kind: NoteKind, title: String, date: String?, amount: Double?, text: String) =
    Note(kind = kind, title = title, text = text, date = date?.let(LocalDate::parse), amount = amount, todos = emptyList(), photoPath = null)

/** The exam's own notebook. Everyone uses the same ten notes, so scores can be compared. */
val examNotes = listOf(
    note(NoteKind.BILL, "Electricity bill", "2026-12-18", 1840.0, "BESCOM electricity bill. Amount due Rs 1840. Pay by 18 December 2026."),
    note(NoteKind.BILL, "Internet bill", "2026-12-24", 799.0, "Airtel Xstream fiber. Rs 799 for December. Due on 24 December 2026."),
    note(NoteKind.OTHER, "Dentist", "2027-01-08", null, "Dr. Mehta's clinic. Cleaning on Friday, 8 January 2027 at 5 PM. Bring the old X-ray."),
    note(NoteKind.INVITE, "Riya's wedding", "2027-01-09", null, "Riya and Kabir are getting married on 9 January 2027 at Sunder Mahal, Jaipur. Lunch at 1 PM."),
    note(NoteKind.WHITEBOARD, "Sprint board", "2026-12-23", null, "Whiteboard: fix the login crash, add dark mode, ship version 2.3 by 23 December."),
    note(NoteKind.HANDWRITTEN, "Groceries", null, null, "Buy milk, eggs, atta and onions."),
    note(NoteKind.HANDWRITTEN, "Mummy ki dawai", "2026-12-20", null, "Mummy ki BP ki dawai khatam ho rahi hai. Refill by 20 December."),
    note(NoteKind.OTHER, "Rent", null, 18000.0, "Rent Rs 18000 to Mr. Rao by the 5th of every month."),
    note(NoteKind.OTHER, "Gym", "2026-12-31", 6000.0, "Gym membership ends on 31 December 2026. A one-year renewal costs Rs 6000."),
    note(NoteKind.OTHER, "Car service", "2026-12-28", null, "10,000 km service booked at the Hyundai service centre on 28 December 2026 at 10 AM."),
)

/** In-memory stand-ins for Room, so the exam never touches the real notebook. */
class InMemoryNoteRepository : NoteRepository {
    private val saved = MutableStateFlow(emptyList<Note>())
    override fun observeAll(): Flow<List<Note>> = saved
    override suspend fun getAll() = saved.value
    override suspend fun getById(id: Long) = saved.value.find { it.id == id }
    override suspend fun insert(note: Note): Long = (saved.value.size + 1L).also { saved.value += note.copy(id = it) }
}

class InMemoryChunkDao : ChunkDao {
    private val pieces = mutableListOf<ChunkEntity>()
    override suspend fun insert(chunks: List<ChunkEntity>) { pieces += chunks }
    override suspend fun deleteNote(noteId: Long) { pieces.removeAll { it.noteId == noteId } }
    override suspend fun deleteOtherModels(modelId: String) { pieces.removeAll { it.modelId != modelId } }
    override suspend fun indexedNotes() = pieces.map { it.noteId }.distinct()
    override suspend fun forModel(modelId: String) = pieces.filter { it.modelId == modelId }
}

/** The exam notes and their index, built with the same index code as the app, but kept in memory. */
class ExamNotebook(embeddings: EmbeddingRepository, private val contents: List<Note> = examNotes) {
    val notes: NoteRepository = InMemoryNoteRepository()
    val index: NoteIndexRepository = NoteIndexRepositoryImpl(notes, InMemoryChunkDao(), embeddings)

    /** Saves the notes once and indexes them. Not Done if the embedding model is missing or fails. */
    suspend fun open(): EmbeddingOutcome<Int> {
        if (notes.getAll().isEmpty()) contents.forEach { notes.insert(it) }
        return index.catchUp()
    }
}
