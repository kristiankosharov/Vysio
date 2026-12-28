package com.vysio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vysio.ui.attack.AttackLabRoute
import com.vysio.ui.components.AuroraBackground
import com.vysio.ui.conversation.ConversationRoute
import com.vysio.ui.costs.CostsRoute
import com.vysio.ui.detail.NoteDetailRoute
import com.vysio.ui.exam.ExamRoute
import com.vysio.ui.experiment.ExperimentRoute
import com.vysio.ui.health.HealthRoute
import com.vysio.ui.meaning.MeaningLabRoute
import com.vysio.ui.memory.MemoryRoute
import com.vysio.ui.navigation.RouteScope
import com.vysio.ui.navigation.RouteStores
import com.vysio.ui.navigation.Tab
import com.vysio.ui.navigation.TabStacks
import com.vysio.ui.navigation.VysioBottomBar
import com.vysio.ui.production.ProductionLinks
import com.vysio.ui.production.ProductionRoute
import com.vysio.ui.search.SearchRoute
import com.vysio.ui.search.SearchTestRoute
import com.vysio.ui.snap.SnapRoute
import com.vysio.ui.snap.SnapUiState
import com.vysio.ui.snap.SnapViewModel
import com.vysio.ui.tasks.TasksRoute
import com.vysio.ui.tasks.TasksViewModel
import com.vysio.ui.week.ThisWeekRoute
import java.net.URLDecoder
import java.net.URLEncoder

/** Where a tab is. Saved as a plain string, so the back stacks survive rotation and process death. */
private sealed interface Destination {
    data object Notes : Destination
    data object Tasks : Destination
    /** Ask your notes, or give Vysio a goal: the middle button. */
    data object Vysio : Destination
    data object Search : Destination
    data object PhotoLab : Destination
    data object MeaningLab : Destination
    data object SearchTest : Destination
    data object Exam : Destination
    data object AttackLab : Destination
    data object Costs : Destination
    data object Health : Destination
    data object ThisWeek : Destination
    data object Production : Destination
    data object Memory : Destination
    /** [quote]: words to highlight, when opened from an answer's source. */
    data class NoteDetail(val id: Long, val quote: String? = null) : Destination
}

private fun String.encoded(): String = URLEncoder.encode(this, Charsets.UTF_8)
private fun String.decoded(): String = URLDecoder.decode(this, Charsets.UTF_8)

private fun Destination.route(): String = when (this) {
    Destination.Notes -> Tab.NOTES.root
    Destination.Tasks -> Tab.TASKS.root
    Destination.Vysio -> Tab.VYSIO.root
    Destination.Search -> Tab.SEARCH.root
    Destination.PhotoLab -> "photo-lab"
    Destination.MeaningLab -> "meaning-lab"
    Destination.SearchTest -> "search-test"
    Destination.Exam -> "exam"
    Destination.AttackLab -> "attack-lab"
    Destination.Costs -> "costs"
    Destination.Health -> "ai-health"
    Destination.ThisWeek -> "this-week"
    Destination.Production -> "production"
    Destination.Memory -> "memory"
    is Destination.NoteDetail -> "note/$id" + (quote?.let { "?" + it.encoded() } ?: "")
}

private fun destination(route: String): Destination = when {
    route == Tab.TASKS.root -> Destination.Tasks
    route == Tab.VYSIO.root -> Destination.Vysio
    route == Tab.SEARCH.root -> Destination.Search
    route == "photo-lab" -> Destination.PhotoLab
    route == "meaning-lab" -> Destination.MeaningLab
    route == "search-test" -> Destination.SearchTest
    route == "exam" -> Destination.Exam
    route == "attack-lab" -> Destination.AttackLab
    route == "costs" -> Destination.Costs
    route == "ai-health" -> Destination.Health
    route == "this-week" -> Destination.ThisWeek
    route == "production" -> Destination.Production
    route == "memory" -> Destination.Memory
    route.startsWith("note/") -> {
        val (id, quote) = route.removePrefix("note/").split("?", limit = 2).let { it[0] to it.getOrNull(1)?.decoded() }
        id.toLongOrNull()?.let { Destination.NoteDetail(it, quote) } ?: Destination.Notes
    }
    else -> Destination.Notes
}

/**
 * Four tabs (Notes, Tasks, Vysio, Search) and + for a new photo. Each tab keeps its own back stack,
 * and the bar shows on each tab's first screen. Switching tabs fades; opening a screen slides in.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VysioRoot() {
    var saved by rememberSaveable { mutableStateOf(TabStacks().save()) }
    val nav = TabStacks.restore(saved)
    var forward by rememberSaveable { mutableStateOf(true) }
    var addOpen by rememberSaveable { mutableStateOf(false) }
    val go = { next: TabStacks, isForward: Boolean -> forward = isForward; addOpen = false; saved = next.save() }
    val open = { to: Destination -> go(nav.open(to.route()), true) }
    val select = { tab: Tab -> go(nav.select(tab), true) }
    val holder = rememberSaveableStateHolder()
    val stores = viewModel<RouteStores>()

    // The same ViewModels the screens use: the bar hides while a photo is read or reviewed, and counts overdue tasks.
    val snap by hiltViewModel<SnapViewModel>().state
    val tasks by hiltViewModel<TasksViewModel>().state
    val showBar = nav.atRoot && !(nav.tab == Tab.NOTES && snap.snap != SnapUiState.Idle) && !WindowInsets.isImeVisible

    BackHandler(enabled = addOpen) { addOpen = false }
    BackHandler(enabled = !addOpen && nav.back() != null && !(nav.tab == Tab.NOTES && snap.snap != SnapUiState.Idle)) {
        nav.back()?.let { go(it, false) }
    }

    AuroraBackground {
        Box(Modifier.fillMaxSize()) {
            // Room for the floating bar under tab screens; Notes' list already scrolls under it.
            val barSpace = if (showBar && nav.tab != Tab.NOTES) {
                Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)).padding(bottom = 108.dp)
            } else Modifier
            AnimatedContent(
                targetState = nav.tab to nav.route,
                transitionSpec = {
                    when {
                        initialState.first != targetState.first -> fadeIn() togetherWith fadeOut()
                        forward -> (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                        else -> (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it } + fadeOut())
                    }
                },
                modifier = Modifier.fillMaxSize().then(barSpace),
                label = "root",
            ) { (tab, route) ->
                // Each screen keeps its typed text and scroll position while another tab is open.
                holder.SaveableStateProvider("${tab.name} $route") {
                    when (val target = destination(route)) {
                        Destination.Notes -> SnapRoute(
                            onOpenNote = { open(Destination.NoteDetail(it)) },
                            menuOpen = addOpen,
                            onMenuOpenChange = { addOpen = it },
                            onOpenMemory = { open(Destination.Memory) },
                            onOpenPhotoLab = { open(Destination.PhotoLab) },
                            onOpenMeaningLab = { open(Destination.MeaningLab) },
                            onOpenSearchTest = { open(Destination.SearchTest) },
                            onOpenProduction = { open(Destination.Production) },
                        )
                        Destination.Tasks -> TasksRoute()
                        Destination.Vysio -> ConversationRoute(
                            onOpenNote = { id, quote -> open(Destination.NoteDetail(id, quote)) },
                            onOpenTasks = { select(Tab.TASKS) },
                        )
                        Destination.Search -> SearchRoute(onOpenNote = { open(Destination.NoteDetail(it)) })
                        Destination.PhotoLab -> ExperimentRoute(onBack = { nav.back()?.let { go(it, false) } })
                        Destination.MeaningLab -> MeaningLabRoute(onBack = { nav.back()?.let { go(it, false) } })
                        Destination.SearchTest -> SearchTestRoute(onBack = { nav.back()?.let { go(it, false) } })
                        Destination.Exam -> ExamRoute(onBack = { nav.back()?.let { go(it, false) } })
                        Destination.AttackLab -> AttackLabRoute(onBack = { nav.back()?.let { go(it, false) } })
                        Destination.Costs -> CostsRoute(onBack = { nav.back()?.let { go(it, false) } })
                        Destination.Health -> HealthRoute(onBack = { nav.back()?.let { go(it, false) } })
                        Destination.ThisWeek -> ThisWeekRoute(
                            onBack = { nav.back()?.let { go(it, false) } },
                            onOpenNote = { open(Destination.NoteDetail(it)) },
                        )
                        Destination.Production -> ProductionRoute(
                            onBack = { nav.back()?.let { go(it, false) } },
                            links = ProductionLinks(
                                exam = { open(Destination.Exam) },
                                attackLab = { open(Destination.AttackLab) },
                                costs = { open(Destination.Costs) },
                                health = { open(Destination.Health) },
                                thisWeek = { open(Destination.ThisWeek) },
                            ),
                        )
                        Destination.Memory -> MemoryRoute(onBack = { nav.back()?.let { go(it, false) } })
                        is Destination.NoteDetail -> {
                            // Once a note has slid away, drop the ViewModels of every note no longer open. A rotation keeps them.
                            DisposableEffect(route) { onDispose { stores.keepOnly(TabStacks.restore(saved).routes) } }
                            RouteScope(stores, route) {
                                NoteDetailRoute(
                                    noteId = target.id,
                                    highlight = target.quote,
                                    onBack = { nav.back()?.let { go(it, false) } },
                                    onOpenNote = { open(Destination.NoteDetail(it)) },
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showBar,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                VysioBottomBar(
                    selected = nav.tab,
                    overdue = tasks.rows.orEmpty().count { it.overdue },
                    addOpen = addOpen,
                    onSelect = select,
                    // + works from any tab: it goes to Notes, where the photo actions live.
                    onToggleAdd = {
                        if (nav.tab == Tab.NOTES) addOpen = !addOpen
                        else { go(nav.select(Tab.NOTES).let { if (it.atRoot) it else it.select(Tab.NOTES) }, true); addOpen = true }
                    },
                    modifier = Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}
