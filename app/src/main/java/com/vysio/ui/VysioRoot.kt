package com.vysio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.vysio.ui.assistant.AssistantRoute
import com.vysio.ui.components.AuroraBackground
import com.vysio.ui.detail.NoteDetailRoute
import com.vysio.ui.experiment.ExperimentRoute
import com.vysio.ui.goals.GoalsRoute
import com.vysio.ui.meaning.MeaningLabRoute
import com.vysio.ui.memory.MemoryRoute
import com.vysio.ui.search.SearchRoute
import com.vysio.ui.search.SearchTestRoute
import com.vysio.ui.snap.SnapRoute
import com.vysio.ui.tasks.TasksRoute
import java.net.URLDecoder
import java.net.URLEncoder

/** Where the app is. Saved as a plain string, so the back stack survives rotation and process death. */
private sealed interface Destination {
    data object Notes : Destination
    data object PhotoLab : Destination
    data object MeaningLab : Destination
    data class Search(val query: String = "") : Destination
    data object SearchTest : Destination
    /** Ask your notes, or ask Vysio to do something: the middle button. */
    data object Ask : Destination
    data object Tasks : Destination
    data object Goals : Destination
    data object Memory : Destination
    /** [quote]: words to highlight, when opened from an answer's citation. */
    data class NoteDetail(val id: Long, val quote: String? = null) : Destination
}

private fun String.encoded(): String = URLEncoder.encode(this, Charsets.UTF_8)
private fun String.decoded(): String = URLDecoder.decode(this, Charsets.UTF_8)

private fun Destination.route(): String = when (this) {
    Destination.Notes -> "notes"
    Destination.PhotoLab -> "photo-lab"
    Destination.MeaningLab -> "meaning-lab"
    is Destination.Search -> "search?" + query.encoded()
    Destination.SearchTest -> "search-test"
    Destination.Ask -> "ask"
    Destination.Tasks -> "tasks"
    Destination.Goals -> "goals"
    Destination.Memory -> "memory"
    is Destination.NoteDetail -> "note/$id" + (quote?.let { "?" + it.encoded() } ?: "")
}

private fun destination(route: String): Destination = when {
    route == "photo-lab" -> Destination.PhotoLab
    route == "meaning-lab" -> Destination.MeaningLab
    route.startsWith("search?") -> Destination.Search(route.removePrefix("search?").decoded())
    route == "search-test" -> Destination.SearchTest
    route == "ask" -> Destination.Ask
    route == "tasks" -> Destination.Tasks
    route == "goals" -> Destination.Goals
    route == "memory" -> Destination.Memory
    route.startsWith("note/") -> {
        val (id, quote) = route.removePrefix("note/").split("?", limit = 2).let { it[0] to it.getOrNull(1)?.decoded() }
        id.toLongOrNull()?.let { Destination.NoteDetail(it, quote) } ?: Destination.Notes
    }
    else -> Destination.Notes
}

/** The top-level screens. New ones slide in from the right; back slides them out again. */
@Composable
fun VysioRoot() {
    var routes by rememberSaveable { mutableStateOf(arrayListOf("notes")) }
    var forward by rememberSaveable { mutableStateOf(true) }
    val open = { to: Destination -> forward = true; routes = ArrayList(routes + to.route()) }
    val back = { forward = false; routes = ArrayList(routes.dropLast(1)) }

    AuroraBackground {
        AnimatedContent(
            targetState = destination(routes.last()),
            transitionSpec = {
                if (forward) {
                    (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "root",
        ) { target ->
            if (target != Destination.Notes) BackHandler(onBack = back)
            when (target) {
                Destination.Notes -> SnapRoute(
                    onOpenNote = { open(Destination.NoteDetail(it)) },
                    onOpenPhotoLab = { open(Destination.PhotoLab) },
                    onOpenMeaningLab = { open(Destination.MeaningLab) },
                    onOpenSearch = { open(Destination.Search()) },
                    onOpenAsk = { open(Destination.Ask) },
                    onOpenTasks = { open(Destination.Tasks) },
                    onOpenGoals = { open(Destination.Goals) },
                )
                Destination.PhotoLab -> ExperimentRoute(onBack = back)
                Destination.MeaningLab -> MeaningLabRoute(onBack = back)
                is Destination.Search -> SearchRoute(
                    initialQuery = target.query,
                    onBack = back,
                    onOpenNote = { open(Destination.NoteDetail(it)) },
                    onOpenTest = { open(Destination.SearchTest) },
                )
                Destination.SearchTest -> SearchTestRoute(onBack = back)
                Destination.Ask -> AssistantRoute(
                    onBack = back,
                    onOpenTasks = { open(Destination.Tasks) },
                    onOpenNote = { id, quote -> open(Destination.NoteDetail(id, quote)) },
                )
                Destination.Tasks -> TasksRoute(onBack = back)
                Destination.Goals -> GoalsRoute(
                    onBack = back,
                    onOpenTasks = { open(Destination.Tasks) },
                    onOpenMemory = { open(Destination.Memory) },
                )
                Destination.Memory -> MemoryRoute(onBack = back)
                is Destination.NoteDetail -> NoteDetailRoute(
                    noteId = target.id,
                    highlight = target.quote,
                    onBack = back,
                    onOpenNote = { open(Destination.NoteDetail(it)) },
                )
            }
        }
    }
}
