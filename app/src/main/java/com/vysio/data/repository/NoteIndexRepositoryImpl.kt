package com.vysio.data.repository

import com.vysio.data.index.chunkText
import com.vysio.data.index.toBytes
import com.vysio.data.index.toFloats
import com.vysio.data.local.ChunkDao
import com.vysio.data.local.ChunkEntity
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.IndexedChunk
import com.vysio.data.model.Note
import javax.inject.Inject

class NoteIndexRepositoryImpl @Inject constructor(
    private val notes: NoteRepository,
    private val chunks: ChunkDao,
    private val embeddings: EmbeddingRepository,
) : NoteIndexRepository {

    override suspend fun add(note: Note): EmbeddingOutcome<Int> {
        val modelId = embeddings.modelId() ?: return EmbeddingOutcome.ModelMissing(embeddings.modelFolder)
        val rows = chunkText(listOf(note.title, note.text, note.todos.joinToString("\n")).joinToString("\n")).map { piece ->
            when (val vector = embeddings.forDocument(note.title, piece)) {
                is EmbeddingOutcome.Done -> ChunkEntity(noteId = note.id, text = piece, vector = vector.value.toBytes(), modelId = modelId)
                is EmbeddingOutcome.ModelMissing -> return vector
                is EmbeddingOutcome.Failed -> return vector
            }
        }
        chunks.replace(note.id, rows)
        return EmbeddingOutcome.Done(rows.size)
    }

    override suspend fun catchUp(): EmbeddingOutcome<Int> {
        val modelId = embeddings.modelId() ?: return EmbeddingOutcome.ModelMissing(embeddings.modelFolder)
        chunks.deleteOtherModels(modelId) // a new model means new vectors
        val done = chunks.indexedNotes().toSet()
        val todo = notes.getAll().filter { it.id !in done }
        todo.forEach { note ->
            val outcome = add(note)
            if (outcome !is EmbeddingOutcome.Done) return outcome
        }
        return EmbeddingOutcome.Done(todo.size)
    }

    override suspend fun remove(noteId: Long) = chunks.deleteNote(noteId)

    override suspend fun chunks(): List<IndexedChunk> {
        val modelId = embeddings.modelId() ?: return emptyList()
        return chunks.forModel(modelId).map { IndexedChunk(it.noteId, it.text, it.vector.toFloats()) }
    }
}
