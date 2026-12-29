package com.morainet.mcos.android.demo.shell

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal enum class TaskAction { PIN, UNPIN, ARCHIVE, RESTORE, DELETE }

internal enum class HistorySection { PINNED, TODAY, YESTERDAY, WEEK, OLDER }

internal fun groupHistory(
    entries: List<TaskHistoryEntry>,
    zone: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zone),
): Map<HistorySection, List<TaskHistoryEntry>> = entries.asSequence()
    .filterNot { it.archived }
    .groupBy { entry ->
        val date = entry.updatedAtMs?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        when {
            entry.pinned -> HistorySection.PINNED
            date == null -> HistorySection.OLDER
            date >= today -> HistorySection.TODAY
            date == today.minusDays(1) -> HistorySection.YESTERDAY
            date >= today.minusDays(6) -> HistorySection.WEEK
            else -> HistorySection.OLDER
        }
    }.toSortedMap()

/** Validate the entire selection before publishing a single workspace snapshot. */
internal fun TaskWorkspace.editedTasks(ids: Set<String>, action: TaskAction): List<SavedTask>? {
    if (ids.isEmpty()) return null
    val targets = tasks.filter { it.id in ids && it.visibleInHistory }
    if (targets.size != ids.size) return null
    if (action == TaskAction.DELETE && targets.any { it.resumeAtMs != null || it.unfinished }) return null
    return tasks.mapNotNull { task ->
        if (task.id !in ids) return@mapNotNull task
        when (action) {
            TaskAction.PIN -> task.copy(pinned = true, archived = false)
            TaskAction.UNPIN -> task.copy(pinned = false)
            TaskAction.ARCHIVE -> task.copy(archived = true, pinned = false)
            TaskAction.RESTORE -> task.copy(archived = false)
            TaskAction.DELETE -> null
        }
    }
}
