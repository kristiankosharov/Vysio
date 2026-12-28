package com.vysio.ui.navigation

/** The bottom bar's tabs. Each keeps its own back stack, starting at [root]. */
enum class Tab(val label: String, val root: String) {
    NOTES("Notes", "notes"),
    TASKS("Tasks", "tasks"),
    VYSIO("Vysio", "vysio"),
    SEARCH("Search", "search"),
}

/**
 * Where the app is: the open [tab] and a stack of routes per tab, the tab's root first.
 * Plain data, so it can be tested and saved as strings.
 */
data class TabStacks(
    val tab: Tab = Tab.NOTES,
    val stacks: Map<Tab, List<String>> = Tab.entries.associateWith { listOf(it.root) },
) {
    val route: String get() = stack(tab).last()
    /** Every screen that is open in any tab, under another one or not. */
    val routes: Set<String> get() = stacks.values.flatten().toSet()
    /** The bar shows only on a tab's first screen; deeper screens get the whole height. */
    val atRoot: Boolean get() = stack(tab).size == 1

    private fun stack(t: Tab) = stacks[t].orEmpty().ifEmpty { listOf(t.root) }

    fun open(route: String) = copy(stacks = stacks + (tab to stack(tab) + route))

    /** A tap on the open tab goes back to its first screen; any other tab opens where it was left. */
    fun select(t: Tab) = if (t == tab) copy(stacks = stacks + (t to listOf(t.root))) else copy(tab = t)

    /** One screen back in this tab, then to Notes. Null on Notes' first screen: the app closes. */
    fun back(): TabStacks? = when {
        !atRoot -> copy(stacks = stacks + (tab to stack(tab).dropLast(1)))
        tab != Tab.NOTES -> copy(tab = Tab.NOTES)
        else -> null
    }

    /** One string per tab, the open one first: "TAB\troute\troute". Routes are URL-encoded, so no tabs inside. */
    fun save(): ArrayList<String> =
        ArrayList((listOf(tab) + Tab.entries.filter { it != tab }).map { t -> (listOf(t.name) + stack(t)).joinToString("\t") })

    companion object {
        /** Anything that doesn't read back starts fresh on Notes. */
        fun restore(saved: List<String>): TabStacks {
            val stacks = saved.mapNotNull { line ->
                val parts = line.split("\t")
                val t = Tab.entries.find { it.name == parts.first() } ?: return@mapNotNull null
                t to parts.drop(1).ifEmpty { listOf(t.root) }
            }.toMap()
            val tab = saved.firstOrNull()?.substringBefore("\t")?.let { name -> Tab.entries.find { it.name == name } } ?: Tab.NOTES
            return TabStacks(tab, Tab.entries.associateWith { stacks[it] ?: listOf(it.root) })
        }
    }
}
