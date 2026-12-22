package com.vysio.ui.exam

import android.util.Log
import androidx.appstate.transform.transform
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vysio.data.model.JudgeReply
import com.vysio.data.model.JudgeSetup
import com.vysio.domain.model.Agreement
import com.vysio.domain.model.Final
import com.vysio.domain.model.Graded
import com.vysio.domain.model.TrapResult
import com.vysio.domain.model.TwoGrades
import com.vysio.domain.model.traps
import com.vysio.domain.usecase.JudgeExamUseCase
import com.vysio.domain.usecase.agreement
import com.vysio.domain.usecase.judgeLines
import com.vysio.di.DefaultDispatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** How many of the last run's answers you grade yourself. */
const val TO_GRADE = 10

enum class JudgeTask { TRAPS, MINE, RUN }

/** The judge's grade for one answer you graded. [error]: it didn't answer, so there is no grade to compare. */
data class JudgeGrade(val passed: Boolean, val reason: String, val error: Boolean = false)

@Immutable
data class JudgeState(
    val setup: JudgeSetup = JudgeSetup(),
    val busy: JudgeTask? = null,
    val progress: Int = 0,
    val progressOf: Int = 0,
    val traps: List<TrapResult>? = null, // for this setup
    val toGrade: List<Graded> = emptyList(),
    val mine: Map<String, Boolean> = emptyMap(),
    val judgeGrades: Map<String, JudgeGrade>? = null, // hidden until you've graded them all
    val agreement: Agreement? = null,
    val finals: List<Final>? = null,
    val lastRunSize: Int = 0,
) {
    val trusted get() = traps?.all { it.caught } == true
    val allGraded get() = toGrade.isNotEmpty() && toGrade.all { it.case.question in mine }
    val judgeErrors get() = judgeGrades?.values?.count { it.error } ?: 0
}

@HiltViewModel
class JudgeViewModel internal constructor(
    private val judging: JudgeExamUseCase,
    private val pauseMs: Long,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        judging: JudgeExamUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(judging, 4_000, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private var setup by mutableStateOf(JudgeSetup())
    private var busy by mutableStateOf<JudgeTask?>(null)
    private var progress by mutableIntStateOf(0)
    private var progressOf by mutableIntStateOf(0)
    private var trapResults by mutableStateOf<List<TrapResult>?>(null)
    private var lastRun by mutableStateOf(emptyList<Graded>())
    private var mine by mutableStateOf(emptyMap<String, Boolean>())
    private var judgeGrades by mutableStateOf<Map<String, JudgeGrade>?>(null)
    private var finals by mutableStateOf<List<Final>?>(null)

    val state: State<JudgeState> = transform(
        initialValue = JudgeState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        val toGrade = pickToGrade(lastRun)
        val grades = judgeGrades
        JudgeState(
            setup = setup,
            busy = busy,
            progress = progress,
            progressOf = progressOf,
            traps = trapResults,
            toGrade = toGrade,
            mine = mine,
            judgeGrades = grades,
            agreement = grades?.let { g -> agreement(twoGrades(toGrade, mine, g)) },
            finals = finals,
            lastRunSize = lastRun.size,
        )
    }

    init { reload() }

    /** Reads the last exam run again: the Exam tab may have made a new one. A new run starts the grading over. */
    fun reload() {
        viewModelScope.launch {
            val run = judging.lastRun()
            if (run != lastRun) {
                lastRun = run
                mine = emptyMap()
                judgeGrades = null
                finals = null
            }
        }
    }

    /** A new judge has to prove itself again; your own grades stay. */
    fun change(next: JudgeSetup) {
        if (busy != null || next == setup) return
        setup = next
        trapResults = null
        judgeGrades = null
        finals = null
    }

    fun testJudge() = work(JudgeTask.TRAPS, traps.size) {
        val results = judging.testTraps(setup, pauseMs) { progress = it }
        trapResults = results
        Log.i(TAG, "Traps, ${setup.label}: ${results.count { it.caught }}/${results.size} caught")
        results.forEach { r ->
            val mark = if (r.caught) "CAUGHT" else "JUDGE MISSED"
            Log.i(TAG, "  $mark ${r.trap.tests}: ${r.verdict?.passed?.let { if (it) "pass" else "fail" } ?: "error"} | ${r.verdict?.reason ?: r.error}")
        }
    }

    fun grade(question: String, passed: Boolean) {
        if (judgeGrades != null) return // graded and compared: start over by running the exam again
        mine = mine + (question to passed)
    }

    /**
     * Only after you've graded every answer, so the judge's grades can't sway yours.
     * Called again, it asks only about the answers the judge gave no grade for.
     */
    fun compare() {
        val answers = pickToGrade(lastRun)
        if (!answers.all { it.case.question in mine } || answers.isEmpty()) return
        val before = judgeGrades.orEmpty()
        val ask = answers.filter { before[it.case.question]?.error != false }
        if (ask.isEmpty()) return
        work(JudgeTask.MINE, ask.size) {
            val judge = judging.judge(setup)
            val grades = before.toMutableMap()
            ask.forEachIndexed { i, a ->
                if (i > 0) delay(pauseMs)
                val grade = when (val reply = judge(a.case.question, a.reply)) {
                    is JudgeReply.Judged -> JudgeGrade(reply.verdict.passed, reply.verdict.reason)
                    is JudgeReply.Failed -> JudgeGrade(false, "Error: ${reply.error}", error = true)
                }
                grades[a.case.question] = grade
                judgeGrades = grades.toMap() // show each grade as it comes
                progress = i + 1
                val judged = if (grade.error) "no grade" else if (grade.passed) "pass" else "fail"
                Log.i(TAG, "  mine ${if (mine.getValue(a.case.question)) "pass" else "fail"}, judge $judged: ${a.case.question} | ${grade.reason}")
            }
            val a = agreement(twoGrades(answers, mine, grades))
            Log.i(TAG, "Agree on ${a.same}/${a.total}; kinder ${a.judgeKinder}; harder ${a.judgeHarsher}; no grade ${grades.values.count { it.error }}")
        }
    }

    /** The whole last run, word checks and judge together. Only a judge that caught every trap. */
    fun judgeRun() {
        if (trapResults?.all { it.caught } != true) return
        val run = lastRun
        work(JudgeTask.RUN, run.count { it.answered && it.passed }) {
            val result = judging.judgeRun(setup, run, pauseMs) { progress = it }
            finals = result
            judgeLines(result).forEach { Log.i(TAG, it) }
        }
    }

    private fun work(task: JudgeTask, of: Int, block: suspend () -> Unit) {
        if (busy != null) return
        busy = task
        progress = 0
        progressOf = of
        viewModelScope.launch {
            try { block() } finally { busy = null }
        }
    }

    private companion object {
        const val TAG = "Judge"

        /** Only answers the judge really graded: an error is no grade, not a fail. */
        fun twoGrades(answers: List<Graded>, mine: Map<String, Boolean>, judge: Map<String, JudgeGrade>) =
            answers.mapNotNull { a -> judge[a.case.question]?.takeUnless { it.error }?.let { TwoGrades(a.case.question, mine.getValue(a.case.question), it.passed) } }

        /** Real answers first: a refusal has little for you or the judge to grade. */
        fun pickToGrade(run: List<Graded>) = (run.filter { it.answered } + run.filterNot { it.answered }).take(TO_GRADE)
    }
}
