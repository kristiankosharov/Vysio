package com.vysio.domain.model

import com.vysio.data.model.Task
import java.time.LocalDate

/** Not done, and its day has passed. */
fun Task.isOverdue(today: LocalDate): Boolean = !done && due != null && due < today
