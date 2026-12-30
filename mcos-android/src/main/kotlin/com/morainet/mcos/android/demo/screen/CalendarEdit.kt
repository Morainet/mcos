package com.morainet.mcos.android.demo.screen

import java.time.LocalDateTime
import java.time.ZoneId

internal val ScreenEvent.endMillis: Long get() = end ?: start + 3_600_000L

internal enum class CalendarProblem { TITLE, RANGE, START, REMINDER, LOCAL_TIME }

internal fun ScreenEvent.problem(now: Long): CalendarProblem? = when {
    title.isBlank() || title.length > 180 -> CalendarProblem.TITLE
    endMillis <= start -> CalendarProblem.RANGE
    start <= now -> CalendarProblem.START
    reminderMinutes != null && (reminderMinutes !in 0..40320 ||
        start - reminderMinutes * 60_000L <= now) -> CalendarProblem.REMINDER
    else -> null
}

/** Moving the start keeps the duration. A separately selected end never rolls into tomorrow implicitly. */
internal fun ScreenEvent.reschedule(
    changeStart: Boolean,
    value: LocalDateTime,
    zone: ZoneId,
): ScreenEvent? {
    val offset = zone.rules.getValidOffsets(value).singleOrNull() ?: return null
    if (value.year !in 1970..2100) return null
    val time = value.toInstant(offset).toEpochMilli()
    return if (changeStart) copy(start = time, end = end?.let { time + (it - start) })
    else copy(end = time)
}
