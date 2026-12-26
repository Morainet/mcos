package com.morainet.mcos.android.demo.chat

import com.morainet.mcos.android.demo.shell.ChatMessage
import com.morainet.mcos.android.demo.shell.ChatMessageKind
import com.morainet.mcos.android.demo.shell.ChatRole
import com.morainet.mcos.android.demo.shell.ReplyInfo
import com.morainet.mcos.android.demo.shell.ToolCall
import com.morainet.mcos.android.demo.shell.ToolStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationRowsTest {
    private val trace = ChatMessage(
        3L, ChatRole.AGENT, "private result", kind = ChatMessageKind.TOOLS,
        toolCalls = listOf(ToolCall("sys.device.battery", ToolStatus.SUCCEEDED)),
    )
    private val reply = ChatMessage(2L, ChatRole.AGENT, "answer")

    @Test
    fun traceAndReplyStayInOneRowWithStableReplyKey() {
        val live = conversationRows(listOf(trace, reply), reply.id)
        assertEquals(reply.copy(toolCalls = trace.toolCalls), live.single())
        val saved = reply.copy(replyInfo = ReplyInfo(totalMs = 200))
        assertEquals(saved.copy(toolCalls = trace.toolCalls), conversationRows(listOf(trace, saved), null).single())
    }

    @Test
    fun standaloneTracesAndApprovalCardsRemainDistinct() {
        val messages = listOf(trace, reply.copy(kind = ChatMessageKind.PLAN), ChatMessage(4, ChatRole.USER, "More"))
        assertEquals(messages, conversationRows(messages, null))
    }

    @Test
    fun streamingTableDoesNotFlashAnEmptyRowOrChangeLiteralCode() {
        val table = "| A | B |\n| --- | --- |\n"
        assertEquals(table, streamingMarkdown(table + "|"))
        val code = "```\n| A |\n```\n\n"
        assertEquals(code, streamingMarkdown(code + "| A"))
        assertEquals("```\n| A", streamingMarkdown("```\n| A"))
    }
}
