package com.vysio.ui.navigation

/** The bottom bar, left to right: four tabs with Vysio raised in the middle, and + for a new photo. */
enum class BarItem(val label: String, val tab: Tab?) {
    NOTES("Notes", Tab.NOTES),
    TASKS("Tasks", Tab.TASKS),
    VYSIO("Vysio", Tab.VYSIO),
    SEARCH("Search", Tab.SEARCH),
    ADD("Add note", null);

    companion object {
        val center: BarItem get() = entries[entries.size / 2]

        /** What the + button says: it opens the photo actions, and closes them again as ×. */
        fun addLabel(open: Boolean): String = if (open) "Close" else ADD.label

        /** The red number on Tasks; hidden at 0, and "9+" past 9 so it stays small. */
        fun badge(overdue: Int): String? = when {
            overdue <= 0 -> null
            overdue > 9 -> "9+"
            else -> overdue.toString()
        }
    }
}
