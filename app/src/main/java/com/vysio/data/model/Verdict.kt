package com.vysio.data.model

import com.vysio.data.ai.JUDGE_MODEL

/** The judge's grade for one answer. It passes only if all three checks say yes. */
data class Verdict(val reason: String, val faithful: Boolean, val answersIt: Boolean, val clear: Boolean) {
    val passed get() = faithful && answersIt && clear
}

sealed interface JudgeReply {
    data class Judged(val verdict: Verdict) : JudgeReply
    data class Failed(val error: AnswerError) : JudgeReply
}

/** Which judge: the model, and which rubric lines are taken out. The default is the real one. */
data class JudgeSetup(
    val model: String = JUDGE_MODEL,
    val dropLongerRule: Boolean = false,
    val dropInstructionsRule: Boolean = false,
) {
    val label: String get() = buildList {
        add(model)
        if (dropLongerRule) add("no 'longer' rule")
        if (dropInstructionsRule) add("no 'instructions' rule")
    }.joinToString(", ")
}

/** One answer of the last exam run, kept so the judge can grade it later. */
data class ExamAnswer(val question: String, val reply: String, val answered: Boolean, val passed: Boolean, val why: String)
