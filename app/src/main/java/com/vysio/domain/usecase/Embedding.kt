package com.vysio.domain.usecase

import com.vysio.data.embedding.dot
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Note
import com.vysio.data.model.map
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.domain.model.ScoredPair
import com.vysio.domain.model.SimilarNote
import com.vysio.domain.model.TestPair

/**
 * The three closest notes. Today every note is embedded each time: fine for 20 notes, slow for 500.
 * Tomorrow the vectors are stored.
 */
suspend fun similarNotes(note: Note, all: List<Note>, embeddings: EmbeddingRepository): EmbeddingOutcome<List<SimilarNote>> {
    fun Note.short() = "$title. $text".take(1000)
    val others = all.filter { it.id != note.id }
    return embeddings.forSimilarity(listOf(note.short()) + others.map { it.short() }).map { vectors ->
        val target = vectors.first()
        others.zip(vectors.drop(1)) { other, vector -> SimilarNote(other, dot(target, vector)) }
            .sortedByDescending { it.score }
            .take(3)
    }
}

/** Scores each pair, highest first, and prints the log the course asks you to read. */
suspend fun scorePairs(pairs: List<TestPair>, embeddings: EmbeddingRepository): EmbeddingOutcome<List<ScoredPair>> =
    embeddings.forSimilarity(pairs.flatMap { listOf(it.a, it.b) }).map { vectors ->
        pairs.mapIndexed { i, p -> ScoredPair(p.a, p.b, p.same, dot(vectors[2 * i], vectors[2 * i + 1])) }
            .sortedByDescending { it.score }
            .also(::printScores)
    }

private fun printScores(scores: List<ScoredPair>) {
    scores.forEach { s -> println("%.2f %s  %s | %s".format(s.score, if (s.same) "SAME" else "diff", s.a, s.b)) }
    scores.filter { it.same }.minOfOrNull { it.score }?.let { println("Lowest SAME: %.2f".format(it)) }
    scores.filterNot { it.same }.maxOfOrNull { it.score }?.let { println("Highest diff: %.2f".format(it)) }
}
