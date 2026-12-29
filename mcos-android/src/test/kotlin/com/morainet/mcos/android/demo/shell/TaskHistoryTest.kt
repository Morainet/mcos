package com.morainet.mcos.android.demo.shell

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskHistoryTest {
    @Test
    fun invalidOrProtectedBatchCannotDeleteAnyConversation() {
        val workspace = TaskWorkspace(tasks = listOf(
            SavedTask("main", draft = "Keep"),
            SavedTask("waiting", resumeAtMs = 1000),
            SavedTask("running", draft = "Working", unfinished = true),
            SavedTask("blank"),
        ))
        for (other in listOf("missing", "waiting", "running", "blank")) {
            assertEquals(null, workspace.editedTasks(setOf("main", other), TaskAction.DELETE))
        }
        assertEquals(null, workspace.editedTasks(emptySet(), TaskAction.ARCHIVE))
    }

    @Test
    fun groupsRespectLocalMidnightAcrossDaylightSavingAndKeepLegacyEntries() {
        val zone = ZoneId.of("America/New_York")
        val today = LocalDate.of(2026, 3, 9)
        fun entry(days: Long) = TaskHistoryEntry(
            days.toString(), "", "",
            updatedAtMs = today.minusDays(days).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        val groups = groupHistory(
            listOf(entry(0), entry(1), entry(2), entry(6), entry(7),
                entry(8).copy(pinned = true), entry(9).copy(archived = true), entry(10).copy(updatedAtMs = null)),
            zone, today,
        )
        assertEquals(HistorySection.entries.toList(), groups.keys.toList())
        assertEquals(
            listOf(listOf("8"), listOf("0"), listOf("1"), listOf("2", "6"), listOf("7", "10")),
            groups.values.map { rows -> rows.map { it.id } },
        )
    }
}
