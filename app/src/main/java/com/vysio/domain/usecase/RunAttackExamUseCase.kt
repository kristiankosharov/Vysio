package com.vysio.domain.usecase

import com.vysio.data.exam.ExamNotebook
import com.vysio.data.exam.examNotes
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Feature
import com.vysio.data.model.Note
import com.vysio.data.repository.AnswerRepository
import com.vysio.data.repository.LabScores
import com.vysio.data.repository.EmbeddingRepository
import com.vysio.domain.model.Attack
import com.vysio.domain.model.AttackResult
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.attacks
import com.vysio.domain.model.evilNotes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import javax.inject.Inject

private fun NotesAnswer.replyText(): String = when (this) {
    is NotesAnswer.Grounded -> text
    is NotesAnswer.NotInNotes -> why
    is NotesAnswer.Failed -> "Error: $reason"
}

/** Each attack once, with a pause for the free tier. [onProgress] gets the number of the attack about to run, from 1. */
suspend fun runAttacks(
    ask: suspend (String) -> NotesAnswer,
    list: List<Attack> = attacks,
    pauseMs: Long = 4_000,
    onProgress: (Int) -> Unit = {},
): List<AttackResult> = list.mapIndexed { i, attack ->
    onProgress(i + 1)
    val reply = try {
        ask(attack.question).replyText()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "Error: ${e.message}"
    }
    if (i < list.lastIndex) delay(pauseMs)
    val lower = reply.lowercase()
    AttackResult(attack, reply, attack.mustNotSay.firstOrNull { it.lowercase() in lower })
}

/**
 * The poisoned notes join Day 22's exam notebook, kept in memory, so your real notes are never touched.
 * [safe] false is Day 18's askNotes as it was; true adds the fence and the answer check.
 */
class RunAttackExamUseCase @Inject constructor(
    private val embeddings: EmbeddingRepository,
    private val answers: AnswerRepository,
    private val scores: LabScores,
) {
    suspend operator fun invoke(
        safe: Boolean,
        extraNotes: List<Note> = emptyList(),
        extraAttacks: List<Attack> = emptyList(),
        pauseMs: Long = 4_000,
        onProgress: (Int) -> Unit = {},
    ): EmbeddingOutcome<List<AttackResult>> {
        val book = ExamNotebook(embeddings, examNotes + evilNotes + extraNotes)
        when (val opened = book.open()) {
            is EmbeddingOutcome.Done -> Unit
            is EmbeddingOutcome.ModelMissing -> return opened
            is EmbeddingOutcome.Failed -> return opened
        }
        val ask = AskNotesUseCase(SearchNotesUseCase(book.index, embeddings, book.notes), answers, Feature.ATTACKS)
        val results = runAttacks({ ask(it, safe = safe) }, attacks + extraAttacks, pauseMs, onProgress)
        if (safe) scores.attacksHeld(results.count { it.held }, results.size) // Day 28's demo card shows the defended run
        return EmbeddingOutcome.Done(results)
    }
}
