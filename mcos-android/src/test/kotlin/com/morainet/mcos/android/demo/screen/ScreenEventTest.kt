package com.morainet.mcos.android.demo.screen

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenEventTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val sample = """{"title":"读书会","location":"书屋","start":"2027-04-18T14:30","end":"2027-04-18T16:00"}"""

    @Test fun acceptZeroSecondsButNeverSilentlyRound() {
        assertEquals(ScreenEvent.parse(sample, zone), ScreenEvent.parse(sample.replace("14:30", "14:30:00"), zone))
        assertNull(ScreenEvent.parse(sample.replace("14:30", "14:30:45"), zone))
    }

    @Test fun localClockAndVenueArePreserved() {
        val result = requireNotNull(ScreenEvent.parse("```json\n$sample\n```", zone))
        assertEquals("读书会", result.title)
        assertEquals("书屋", result.location)
        assertEquals(Instant.parse("2027-04-18T06:30:00Z").toEpochMilli(), result.start)
        assertEquals(Instant.parse("2027-04-18T08:00:00Z").toEpochMilli(), result.end)
    }

    @Test fun ambiguousAndInvalidResponsesFailClosed() {
        listOf("{}", "[$sample]", sample.replace("16:00", "12:00"), sample.replace("04-18", "02-30"),
            sample.replace("location", "intent"), sample.replace("14:30", ""), sample.replace("读书会", " ")
        ).forEach { assertNull(ScreenEvent.parse(it, zone)) }
    }

    @Test fun ambiguousLocalTimeDuringFallBackIsRejected() {
        assertNull(ScreenEvent.parse("""{"title":"Test","start":"2026-11-01T01:30"}""", ZoneId.of("America/New_York")))
    }

    @Test fun modelDateVariationsPreserveTheSameInstant() {
        val expected = requireNotNull(ScreenEvent.parse(sample, zone))
        for (date in listOf(
            "2027--04-18T14:30", "2027-04--18T14:30:00", "2027/4/18 14:30", "2027年4月18日 14：30",
            "2027-04-18T14:30:00.000+08:00", "2027-04-18 14:30+0800",
        )) {
            assertEquals(expected, ScreenEvent.parse(sample.replace("2027-04-18T14:30", date), zone))
        }
    }

    @Test fun rejectAmbiguousMissingOrOutOfZoneTimes() {
        for (date in listOf(
            "2027-04-31T14:30", "04/05/2027 14:30", "2027---04-18T14:30", "2027-04-18T14:30Z",
            "2027-04-18T14:30:00.1", "2027-04-18T24:00", "2027-04-18", "2027-04-18T14:30+07:00",
        )) {
            assertNull(ScreenEvent.parse(sample.replace("2027-04-18T14:30", date), zone))
        }
    }
}
