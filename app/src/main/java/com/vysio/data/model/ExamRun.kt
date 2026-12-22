package com.vysio.data.model

/** One saved exam run: what was changed ([label]), when, the score, and which questions passed. */
data class ExamRun(val label: String, val time: Long, val score: Int, val total: Int, val passed: List<String>)
