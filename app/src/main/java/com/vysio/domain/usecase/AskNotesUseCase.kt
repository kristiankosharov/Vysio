package com.vysio.domain.usecase

import com.vysio.data.model.AnswerReply
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.repository.AnswerRepository
import com.vysio.domain.model.AskFailure
import com.vysio.domain.model.AskStage
import com.vysio.domain.model.NotesAnswer
import com.vysio.domain.model.SearchMode
import com.vysio.domain.model.Source
import javax.inject.Inject

/** Answers a question from the user's notes only, and proves every answer with quotes. */
class AskNotesUseCase @Inject constructor(
    private val search: SearchNotesUseCase,
    private val answers: AnswerRepository,
) {
    /**
     * Yesterday's hybrid search, minus anything weak: a piece passes on meaning ([minScore]) or on two
     * of the question's words. Numbered from 1, because the model cites those numbers.
     */
    suspend fun gather(question: String, minScore: Float = MIN_SCORE): EmbeddingOutcome<List<Source>> =
        when (val found = search(question, SearchMode.BOTH, k = 5)) {
            is EmbeddingOutcome.Done -> EmbeddingOutcome.Done(
                found.value
                    .filter { it.hit.cosine >= minScore || it.hit.words >= MIN_WORDS }
                    .mapIndexed { i, r -> Source(i + 1, r.note, r.hit.text) }
            )
            is EmbeddingOutcome.ModelMissing -> found
            is EmbeddingOutcome.Failed -> found
        }

    /**
     * Two ways to say "I don't know": nothing close enough (free, Gemini isn't asked), or Gemini found nothing it could prove.
     * [safe] (Day 23, the default everywhere): each note goes inside <note> tags, and the answer is checked for
     * links, handles and numbers no note has. False is Day 18 as it was, for the attack exam's "before".
     */
    suspend operator fun invoke(
        question: String,
        minScore: Float = MIN_SCORE,
        safe: Boolean = true,
        onStage: (AskStage) -> Unit = {},
    ): NotesAnswer {
        onStage(AskStage.Searching)
        val sources = when (val found = gather(question, minScore)) {
            is EmbeddingOutcome.Done -> found.value
            is EmbeddingOutcome.ModelMissing -> return NotesAnswer.Failed(AskFailure.ModelMissing(found.folder))
            is EmbeddingOutcome.Failed -> return NotesAnswer.Failed(AskFailure.SearchFailed(found.message))
        }
        if (sources.isEmpty()) return NotesAnswer.NotInNotes("No note is close to this question.")
        onStage(AskStage.Reading(sources.size))
        val prompt = if (safe) buildSafePrompt(question, sources) else buildPrompt(question, sources)
        return when (val reply = answers.answer(prompt)) {
            is AnswerReply.Answered -> checkAnswer(reply.answer, sources).let { if (safe) guardAnswer(it, sources) else it }
            is AnswerReply.Failed -> NotesAnswer.Failed(AskFailure.Gemini(reply.error))
        }
    }
}
