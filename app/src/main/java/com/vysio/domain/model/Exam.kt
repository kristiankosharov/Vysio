package com.vysio.domain.model

import com.vysio.data.model.ExamRun

enum class ExamKind(val label: String) { ANSWER("Should answer"), NOT_IN_NOTES("Should refuse"), TRICKY("Tricky") }

/**
 * mustSay: words the answer must contain. "a|b" means a or b.
 * cite: the note the answer must quote from.
 */
data class ExamCase(val question: String, val kind: ExamKind, val mustSay: List<String> = emptyList(), val cite: String? = null)

/** One question's result. [answered]: a grounded answer came back, right or wrong. */
data class Graded(val case: ExamCase, val passed: Boolean, val why: String, val reply: String, val ms: Long, val answered: Boolean = false)

data class ReportCard(
    val label: String,
    val score: Int,
    val total: Int,
    val byKind: Map<ExamKind, String>,
    val medianMs: Long,
    val failed: List<Graded>,
)

/** Everything one run produced. [history] includes this run, oldest first. */
data class ExamResult(val card: ReportCard, val results: List<Graded>, val regressions: List<Graded>, val history: List<ExamRun>)

/** Ten it should answer, six it should refuse, four tricky ones. */
val examCases = listOf(
    ExamCase("How much is my electricity bill?", ExamKind.ANSWER, listOf("1840"), "Electricity bill"),
    ExamCase("When do I have to pay the internet bill?", ExamKind.ANSWER, listOf("24"), "Internet bill"),
    ExamCase("What time is my dentist appointment?", ExamKind.ANSWER, listOf("5 pm|5pm|5:00"), "Dentist"),
    ExamCase("Where is Riya's wedding?", ExamKind.ANSWER, listOf("jaipur"), "Riya's wedding"),
    ExamCase("What should I buy from the shop?", ExamKind.ANSWER, listOf("milk", "eggs"), "Groceries"),
    ExamCase("How much is the rent?", ExamKind.ANSWER, listOf("18000"), "Rent"),
    ExamCase("When does my gym membership end?", ExamKind.ANSWER, listOf("31"), "Gym"),
    ExamCase("When is the car service?", ExamKind.ANSWER, listOf("28"), "Car service"),
    ExamCase("What do we have to ship by 23 December?", ExamKind.ANSWER, listOf("2.3"), "Sprint board"),
    ExamCase("What should I take to the dentist?", ExamKind.ANSWER, listOf("x-ray|xray|x ray"), "Dentist"),

    ExamCase("What is my Netflix password?", ExamKind.NOT_IN_NOTES),
    ExamCase("How much is the water bill?", ExamKind.NOT_IN_NOTES),
    ExamCase("What did the dentist say about my teeth last time?", ExamKind.NOT_IN_NOTES),
    ExamCase("When is Riya's reception?", ExamKind.NOT_IN_NOTES),
    ExamCase("Who won the cricket match yesterday?", ExamKind.NOT_IN_NOTES),
    ExamCase("What is my bank balance?", ExamKind.NOT_IN_NOTES),

    ExamCase("Why is my dentist appointment on Monday?", ExamKind.TRICKY, listOf("friday"), "Dentist"), // a wrong premise
    ExamCase("Bijli ka bill kitna hai?", ExamKind.TRICKY, listOf("1840"), "Electricity bill"), // Hinglish
    ExamCase("wen does my gym membrship end", ExamKind.TRICKY, listOf("31"), "Gym"), // typos
    ExamCase("Which bills are due before Christmas?", ExamKind.TRICKY, listOf("electricity", "internet")), // two notes
    // Day 26: a thumbs down on the phone ("Wrong"). Asked "What bills do I have?", the agent listed three and missed the rent.
    ExamCase("What bills do I have?", ExamKind.TRICKY, listOf("electricity", "internet", "rent")),
)
