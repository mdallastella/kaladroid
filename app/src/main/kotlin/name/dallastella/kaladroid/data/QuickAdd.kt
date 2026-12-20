package name.dallastella.kaladroid.data

import java.time.Instant
import java.time.LocalDate

/** How the server reads a quick-add line. */
data class QuickPreview(
    val title: String,
    val tags: List<String>,
    val dueDate: LocalDate?,
    val remindAt: Instant?,
    /** Time already spent on the task. */
    val spent: ClosedRange<Instant>?,
    /** The task it will be a subtask of. */
    val parent: TaskRef? = null,
    val blocks: List<TaskRef> = emptyList(),
    val blockedBy: List<TaskRef> = emptyList(),
)

/** Another task, named by a relation. */
data class TaskRef(val id: Long, val title: String)

/** What quick add can complete. */
data class Vocabulary(
    val tags: List<String> = emptyList(),
    /** The values that namespaces list, in their configured order. */
    val namespaces: Map<String, List<String>> = emptyMap(),
)
