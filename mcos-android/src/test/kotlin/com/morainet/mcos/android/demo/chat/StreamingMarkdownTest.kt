package com.morainet.mcos.android.demo.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamingMarkdownTest {
    @Test
    fun previewCompleteHeaderWhileSeparatorStreams() {
        val intro = "Result\n\n"
        val header = "| Item | Value |\n"
        assertEquals(intro, streamingMarkdown(intro + "| Item"))
        for (suffix in listOf("", "|", "| --", "| :--- | ---: |")) {
            assertEquals(intro + header + "|---|---|", streamingMarkdown(intro + header + suffix))
        }
        assertEquals(intro, streamingMarkdown(intro + "| A \\| B | C |\n| --"))
        val code = "```\n| Item | Value |\n| --"
        assertEquals(code, streamingMarkdown(code))
        val table = intro + header + "| --- | --- |\n| A | 1 |"
        assertEquals(table, streamingMarkdown(table))
        assertEquals(table + "\n", streamingMarkdown(table + "\n"))
    }

    @Test
    fun incompleteBoldSpansAreClosedOnlyDuringRendering() {
        assertEquals("找到 ", streamingMarkdown("找到 **"))
        assertEquals("找到 **demo**", streamingMarkdown("找到 **demo"))
        assertEquals("找到 **demo**", streamingMarkdown("找到 **demo*"))
        assertEquals("找到 **demo**", streamingMarkdown("找到 **demo**"))
        assertEquals("```\n**literal", streamingMarkdown("```\n**literal"))
    }
}
