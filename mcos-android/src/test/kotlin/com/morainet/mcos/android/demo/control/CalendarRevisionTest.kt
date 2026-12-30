package com.morainet.mcos.android.demo.control

import com.morainet.mcos.android.demo.screen.ScreenEvent
import com.morainet.mcos.llm.ToolCall
import com.morainet.mcos.llm.ToolCallResponse
import java.time.ZonedDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarRevisionTest {
    private val now = ZonedDateTime.parse("2026-12-31T18:00+08:00")
    private val start = now.plusDays(1).withHour(15).toInstant().toEpochMilli()
    private val draft = ScreenEvent("例会", "301", start, start + 2_700_000, null)

    private fun apply(goal: String, args: String, current: ScreenEvent = draft): ScreenEvent? {
        val call = ToolCall("1", "calendar_update", Json.parseToJsonElement(args).jsonObject)
        return CalendarRevision.decode(ToolCallResponse.Ok(listOf(call)), current, goal, now)
    }

    @Test fun twoRevisionsPreserveManualDurationAndUnmentionedFields() {
        val moved = requireNotNull(apply("改到四点，地点放在公司会议室", """{"time":"16:00","location":"公司会议室"}"""))
        assertEquals(draft.copy(start = start + 3_600_000, end = start + 6_300_000, location = "公司会议室"), moved)
        val alert = requireNotNull(apply("再提前十五分钟提醒我", """{"reminderMinutes":15}""", moved))
        assertEquals(moved.copy(reminderMinutes = 15), alert)
        assertEquals(moved, apply("取消提醒", """{"removeReminder":true}""", alert))
    }

    @Test fun rejectUnrequestedMissingOrInvalidFields() {
        assertNull(apply("提前一小时提醒我", """{"reminderMinutes":60,"time":"16:30"}"""))
        assertNull(apply("改到四点，地点放在公司会议室", """{"location":"公司会议室"}"""))
        assertNull(apply("改为昨天", """{"date":"2026-12-30"}"""))
        assertNull(apply("改到下午四点", """{"time":"24:00"}"""))
        assertNull(apply("再提前十五分钟提醒我", """{"reminderMinutes":-16}"""))
        assertNull(apply("再提前十五分钟提醒我", """{"removeReminder":true}"""))
        assertNull(apply("取消提醒", """{"removeReminder":false}"""))
        assertNull(apply("提前提醒", """{"reminderMinutes":40321}"""))
        assertNull(apply("添加到日历", """{"location":"公司"}"""))
        assertNull(apply("改标题", """{"title":" "}"""))
    }

    @Test fun independentEditsAreScopedToCurrentDraft() {
        assertEquals(draft.copy(location = "302"), apply("地点换成302", """{"location":"302"}"""))
        assertEquals(draft.copy(title = "评审"), apply("标题改为评审", """{"title":"评审"}"""))
        assertEquals(draft.copy(end = start + 1_800_000), apply("持续半小时", """{"durationMinutes":30}"""))
    }
}
