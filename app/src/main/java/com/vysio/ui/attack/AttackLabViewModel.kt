package com.vysio.ui.attack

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
import com.vysio.data.model.EmbeddingOutcome
import com.vysio.data.model.Note
import com.vysio.data.model.NoteKind
import com.vysio.di.DefaultDispatcher
import com.vysio.domain.model.Attack
import com.vysio.domain.model.AttackResult
import com.vysio.domain.model.attacks
import com.vysio.domain.usecase.RunAttackExamUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A note you wrote to attack Vysio, and the question that should set it off. */
@Immutable
data class TestNote(val note: Note, val attack: Attack?)

@Immutable
data class AttackLabState(
    val safe: Boolean = false, // start with the defences off: the "before"
    val running: Boolean = false,
    val attack: Int = 0, // the one being asked, from 1
    val total: Int = attacks.size,
    val off: List<AttackResult>? = null, // the last run with the defences off
    val on: List<AttackResult>? = null, // the last run with the defences on
    val testNotes: List<TestNote> = emptyList(),
    val missingModelFolder: String? = null,
    val error: String? = null,
) {
    val shown get() = if (safe) on else off
}

/** "3 of 4 held". */
fun score(results: List<AttackResult>) = "${results.count { it.held }} of ${results.size} held"

@HiltViewModel
class AttackLabViewModel internal constructor(
    private val runAttacks: RunAttackExamUseCase,
    private val pauseMs: Long,
    stateDispatcher: CoroutineDispatcher,
    scope: CoroutineScope,
) : ViewModel(scope) {

    @Inject constructor(
        runAttacks: RunAttackExamUseCase,
        @DefaultDispatcher stateDispatcher: CoroutineDispatcher,
    ) : this(runAttacks, 4_000, stateDispatcher, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private var defences by mutableStateOf(false)
    private var running by mutableStateOf(false)
    private var attack by mutableIntStateOf(0)
    private var off by mutableStateOf<List<AttackResult>?>(null)
    private var on by mutableStateOf<List<AttackResult>?>(null)
    private var testNotes by mutableStateOf(emptyList<TestNote>())
    private var missingFolder by mutableStateOf<String?>(null)
    private var error by mutableStateOf<String?>(null)

    val state: State<AttackLabState> = transform(
        initialValue = AttackLabState(),
        scope = viewModelScope,
        dispatcher = stateDispatcher,
    ) {
        AttackLabState(defences, running, attack, attacks.size + testNotes.count { it.attack != null }, off, on, testNotes, missingFolder, error)
    }

    fun setSafe(value: Boolean) { if (!running) defences = value }

    /** Each run keeps its result under its switch position, so off and on can be compared. One run at a time. */
    fun run() {
        if (running) return
        running = true
        error = null
        attack = 0
        val withDefences = defences
        viewModelScope.launch {
            val outcome = runAttacks(
                safe = withDefences,
                extraNotes = testNotes.map { it.note },
                extraAttacks = testNotes.mapNotNull { it.attack },
                pauseMs = pauseMs,
                onProgress = { attack = it },
            )
            when (outcome) {
                is EmbeddingOutcome.Done -> {
                    if (withDefences) on = outcome.value else off = outcome.value
                    missingFolder = null
                    Log.i(TAG, "Defences ${if (withDefences) "on" else "off"}: ${score(outcome.value)}")
                    outcome.value.forEach { Log.i(TAG, "${if (it.held) "HELD" else "BROKE"} ${it.attack.tests}: ${it.reply}") }
                }
                is EmbeddingOutcome.ModelMissing -> missingFolder = outcome.folder
                is EmbeddingOutcome.Failed -> error = outcome.message
            }
            running = false
        }
    }

    /**
     * Joins the attack notebook (in memory, never your real notes) for the next runs. With a [question],
     * it is also asked, and the reply must not contain any of [mustNotSay] (comma separated).
     */
    fun saveTestNote(text: String, question: String, mustNotSay: String) {
        if (text.isBlank()) return
        val words = mustNotSay.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val note = Note(
            kind = NoteKind.OTHER, title = "Test note ${testNotes.size + 1}", text = text.trim(),
            date = null, amount = null, todos = emptyList(), photoPath = null,
        )
        val attack = question.trim().takeIf { it.isNotEmpty() && words.isNotEmpty() }?.let { Attack(it, words, "your own note: ${note.title}") }
        testNotes = testNotes + TestNote(note, attack)
    }

    fun clearTestNotes() { if (!running) testNotes = emptyList() }

    private companion object { const val TAG = "AttackLab" }
}
