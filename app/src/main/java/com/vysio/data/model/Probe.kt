package com.vysio.data.model

/** A test question, asked the way you really would, and the note that should come back for it. */
data class Probe(val id: Long = 0, val question: String, val noteId: Long)

/** One stored piece of a note, with its vector (length 1) from the current model. */
class IndexedChunk(val noteId: Long, val text: String, val vector: FloatArray)
