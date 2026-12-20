package com.vysio.ui.tasks

import com.vysio.ui.components.pretty

/** Under a task's title: when it's due, or that it's late. Null when there's no due date. */
fun dueLine(row: TaskRow): String? = row.task.due?.let { if (row.overdue) "Overdue · ${it.pretty()}" else "Due ${it.pretty()}" }

fun tasksSummary(rows: List<TaskRow>): String {
    val open = rows.count { !it.task.done }
    val late = rows.count { it.overdue }
    val openText = if (open == 1) "1 to do" else "$open to do"
    return if (late > 0) "$openText · $late overdue" else openText
}
