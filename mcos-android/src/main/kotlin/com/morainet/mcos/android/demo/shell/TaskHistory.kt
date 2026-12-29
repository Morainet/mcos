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
