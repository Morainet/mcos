package com.morainet.mcos.android.demo.screen

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarEditTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = LocalDateTime.parse("2027-01-04T12:00").atZone(zone).toInstant().toEpochMilli()
    private val start = now + 3_600_000L
    private val event = ScreenEvent("读书会", "", start, start + 5_400_000L, 30)

    @Test fun movingStartPreservesDurationEvenAcrossMidnight() {
        val time = LocalDateTime.parse("2027-01-05T23:30")
        val moved = requireNotNull(event.reschedule(true, time, zone))
        assertEquals(time.atZone(zone).plusMinutes(90).toInstant().toEpochMilli(), moved.end)
        assertEquals(30, moved.reminderMinutes)
        assertNull(moved.problem(now))
        assertEquals(3_600_000L, moved.copy(end = null).endMillis - moved.start)
    }

    @Test fun rejectInvalidEditsAndExpiredAlerts() {
        assertEquals(CalendarProblem.TITLE, event.copy(title = " ").problem(now))
        assertEquals(CalendarProblem.RANGE, event.copy(end = start).problem(now))
        assertEquals(CalendarProblem.START, event.problem(start))
        assertEquals(CalendarProblem.REMINDER, event.problem(start - 20 * 60_000L))
        assertNull(event.copy(reminderMinutes = null).problem(start - 20 * 60_000L))
        assertNull(event.copy(reminderMinutes = 0).problem(start - 1))
    }

    @Test fun localClockRejectsDstGapOrOverlap() {
        val region = ZoneId.of("America/New_York")
        assertNull(event.reschedule(true, LocalDateTime.parse("2027-03-14T02:30"), region))
        assertNull(event.reschedule(false, LocalDateTime.parse("2027-11-07T01:30"), region))
    }

    @Test fun closedTaskRejectsLateEdits() {
        val task = CalendarTask()
        assertNull(task.event)
        task.edit(event)
        assertNull(task.event)
    }
}
