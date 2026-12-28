package com.vysio.data.model

/**
 * One block as the model wrote it, before anything is checked. [amount] and [due] are read only so a test
 * can show they're ignored: the screen takes both from the note.
 */
data class RawBlock(
    val type: String,
    val text: String = "",
    val noteId: Long? = null,
    val amount: Double? = null,
    val due: String? = null,
    val items: List<String> = emptyList(),
    val action: String? = null,
)

sealed interface ScreenReply {
    data class Designed(val blocks: List<RawBlock>) : ScreenReply
    data class Failed(val error: AnswerError) : ScreenReply
}
