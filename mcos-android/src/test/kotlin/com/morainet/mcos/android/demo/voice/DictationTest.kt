package com.morainet.mcos.android.demo.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationTest {
    @Test fun meterTracksVolumeAndIgnoresUnusedSamples() {
        assertEquals(0f, speechLevel(shortArrayOf(0, 10, Short.MAX_VALUE), 2))
        assertEquals(1f, speechLevel(shortArrayOf(Short.MIN_VALUE), 1))
        val soft = speechLevel(shortArrayOf(300, -300), 2)
        val loud = speechLevel(shortArrayOf(3000, -3000), 2)
        assertTrue(soft > 0f && loud > soft && loud < 1f)
    }

    @Test fun handlesChineseSegmentsAndEnglishWords() {
        assertEquals("帮我查电量", speechText("""{"text":" 帮 我 查 电量 "}""", "text"))
        assertEquals("hello world", speechText("""{"partial":"hello world"}""", "partial"))
        assertEquals("", speechText("{}", "text"))
    }

    @Test fun replacesSelectionInEitherDirectionAndPreservesSurroundings() {
        assertEquals("查电量吗" to 3, insertSpeech("查音量吗", 3, 1, "电量"))
        assertEquals("查电量吗" to 3, insertSpeech("查吗", 1, 1, "电量"))
        assertEquals("check my phone" to 9, insertSpeech("check phone", 6, 6, "my"))
        assertEquals("原文" to 2, insertSpeech("原文", 0, 2, " "))
    }
}
