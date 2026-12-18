package com.vysio.domain.model

import com.vysio.data.model.AnswerError
import com.vysio.data.model.Note

/** A piece of a note sent to Gemini, numbered from 1 so the model can cite it. */
data class Source(val number: Int, val note: Note, val text: String)

/** A quote that was checked: its source exists and its words are really in it. */
data class Citation(val source: Source, val quote: String)

sealed interface NotesAnswer {
    data class Grounded(val text: String, val citations: List<Citation>) : NotesAnswer
    data class NotInNotes(val why: String) : NotesAnswer
    /** No answer either way: worth trying again. */
    data class Failed(val reason: AskFailure) : NotesAnswer
}

sealed interface AskFailure {
    data class ModelMissing(val folder: String) : AskFailure
    data class SearchFailed(val message: String) : AskFailure
    data class Gemini(val error: AnswerError) : AskFailure
}

/** What askNotes is doing right now. [Reading.sources] is also how many pieces go to Gemini. */
sealed interface AskStage {
    data object Searching : AskStage
    data class Reading(val sources: Int) : AskStage
}
