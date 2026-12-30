package com.morainet.mcos.android.demo.control

import com.morainet.mcos.llm.ToolCall
import com.morainet.mcos.llm.ToolCallResponse
import java.time.ZonedDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarPlannerTest {
    private val now = ZonedDateTime.parse("2026-12-30T12:00+08:00")
    private val request = "安排明天下午三点的例会，提前半小时提醒我"
    private val data = """{"title":"例会","start":"2026-12-31T15:00","reminderMinutes":30}"""
    private fun call(args: String) = ToolCall("a", "calendar.create", Json.parseToJsonElement(args).jsonObject)

    @Test fun nativeProposalResolvesToLocalTime() {
        val event = CalendarPlanner.decode(ToolCallResponse.Ok(listOf(call(data))), request, now)
        assertEquals(30, event?.reminderMinutes)
        assertEquals(now.plusDays(1).plusHours(3).toInstant().toEpochMilli(), event?.start)
    }

    @Test fun ignoreUnexpectedActionsAndInvalidAlerts() {
        val ok = ToolCallResponse.Ok(listOf(call(data)))
        assertNull(CalendarPlanner.decode(ok, "添加到日历", now))
        assertNull(CalendarPlanner.decode(ok.copy(toolCalls = listOf(call(data), call(data))), request, now))
        assertNull(CalendarPlanner.decode(ok, request, now.plusDays(2)))
        for (value in listOf("-1", "40321", "1.2", "\"30\"")) {
            val bad = call(data.replace(":30}", ":$value}"))
            assertNull(CalendarPlanner.decode(ToolCallResponse.Ok(listOf(bad)), request, now))
        }
    }

    @Test fun selectSchedulingOnlyForActionRequests() {
        assertTrue(CalendarPlanner.accepts(request))
        assertTrue(CalendarPlanner.accepts("Schedule MCOS Test tomorrow at 3 PM"))
        assertTrue(CalendarPlanner.accepts("把截图上的活动加到日历"))
        assertFalse(CalendarPlanner.accepts("怎么设置提醒"))
        assertFalse(CalendarPlanner.accepts("查一下电量，再打开计算器"))
    }

    @Test fun reminderIsNotMeetingDuration() {
        val args = data.replace("}", ""","end":"2026--12-31T15:30"}""")
        val response = ToolCallResponse.Ok(listOf(call(args)))
        val single = requireNotNull(CalendarPlanner.decode(response, request, now))
        assertNull(single.end)
        assertEquals(30, single.reminderMinutes)
        for (range in listOf("下午三点到三点半", "15:00-15:30", "持续半小时")) {
            val scheduled = CalendarPlanner.decode(response, "安排例会$range，提前30分钟提醒我", now)
            assertEquals(single.start + 30 * 60_000L, scheduled?.end)
        }
        assertEquals(single.start + 30 * 60_000L, CalendarPlanner.decode(response, request, now, true)?.end)
    }

    @Test fun initialRequestDoesNotInviteUnrequestedVenueDurationOrAlarm() {
        val goal = "帮我安排明天下午三点的项目例会"
        val schema = CalendarPlanner.creationTool(goal, false).inputSchema
        assertEquals(setOf("title", "start"), schema.getValue("properties").jsonObject.keys)
        val fabricated = """{"title":"例会","start":"2026-12-31T15:00","location":"线上会议"}"""
        assertNull(CalendarPlanner.decode(ToolCallResponse.Ok(listOf(call(fabricated))), goal, now))
    }
}
