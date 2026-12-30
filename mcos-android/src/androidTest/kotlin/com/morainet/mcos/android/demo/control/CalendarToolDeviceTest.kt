package com.morainet.mcos.android.demo.control

import androidx.test.platform.app.InstrumentationRegistry
import com.morainet.mcos.android.demo.screen.ScreenEvent
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class CalendarToolDeviceTest {
    /** Requires explicit opt-in because this creates a real temporary event on the connected phone. */
    @Test fun verifiedEventAndAlertCanBeUndone() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("temporaryCalendarTest") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(CalendarTool.granted(context))
        val tool = CalendarTool(context.contentResolver)
        val target = tool.targets().first()
        val event = requireNotNull(ScreenEvent.parse(
            """{"title":"MCOS 测试 · 春季读书会","location":"湖畔书屋 302 室",
               "start":"2027-04-18T14:30","end":"2027-04-18T16:00","reminderMinutes":30}""",
            ZoneId.systemDefault(),
        ))
        val entry = CalendarEntry(target, event)
        val result = tool.create(entry)
        val inserted = when (result) {
            is CalendarResult.Created -> result
            is CalendarResult.Incomplete -> result.created
            else -> error("Unexpected result: ${result.javaClass.simpleName}")
        }
        try {
            assertTrue(result is CalendarResult.Created)
            assertEquals(CalendarResult.Duplicate, tool.create(entry))
        } finally {
            assertEquals(CalendarResult.Removed, tool.undo(inserted))
        }
    }
}
