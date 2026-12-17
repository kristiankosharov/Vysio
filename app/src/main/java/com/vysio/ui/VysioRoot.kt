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
import com.vysio.ui.components.AuroraBackground
import com.vysio.ui.detail.NoteDetailRoute
import com.vysio.ui.experiment.ExperimentRoute
import com.vysio.ui.meaning.MeaningLabRoute
import com.vysio.ui.search.SearchRoute
import com.vysio.ui.search.SearchTestRoute
import com.vysio.ui.snap.SnapRoute

/** Where the app is. Saved as a plain string, so the back stack survives rotation and process death. */
private sealed interface Destination {
    data object Notes : Destination
    data object PhotoLab : Destination
    data object MeaningLab : Destination
    data object Search : Destination
    data object SearchTest : Destination
    data class NoteDetail(val id: Long) : Destination
}

private fun Destination.route(): String = when (this) {
    Destination.Notes -> "notes"
    Destination.PhotoLab -> "photo-lab"
    Destination.MeaningLab -> "meaning-lab"
    Destination.Search -> "search"
    Destination.SearchTest -> "search-test"
    is Destination.NoteDetail -> "note/$id"
}

private fun destination(route: String): Destination = when {
    route == "photo-lab" -> Destination.PhotoLab
    route == "meaning-lab" -> Destination.MeaningLab
    route == "search" -> Destination.Search
    route == "search-test" -> Destination.SearchTest
    route.startsWith("note/") -> route.removePrefix("note/").toLongOrNull()?.let(Destination::NoteDetail) ?: Destination.Notes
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
                    onOpenSearch = { open(Destination.Search) },
                )
                Destination.PhotoLab -> ExperimentRoute(onBack = back)
                Destination.MeaningLab -> MeaningLabRoute(onBack = back)
                Destination.Search -> SearchRoute(
                    onBack = back,
                    onOpenNote = { open(Destination.NoteDetail(it)) },
                    onOpenTest = { open(Destination.SearchTest) },
                )
                Destination.SearchTest -> SearchTestRoute(onBack = back)
                is Destination.NoteDetail -> NoteDetailRoute(
                    noteId = target.id,
                    onBack = back,
                    onOpenNote = { open(Destination.NoteDetail(it)) },
                )
            }
        }
    }
}
