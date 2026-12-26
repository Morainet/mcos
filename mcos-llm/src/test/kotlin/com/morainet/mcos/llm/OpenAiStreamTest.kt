package com.morainet.mcos.llm

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OpenAiStreamTest {
    @Test
    fun `tool arguments are joined only after completion and validated`() {
        val stream = OpenAiStream()
        stream.receive(choice(
            """{"delta":{"tool_calls":[{"index":0,"id":"call_1","function":{"name":"photo.enhance","arguments":"{"}}]}}""",
        ))
        assertFailsWith<LlmTransportException> { stream.result() }
        stream.receive(choice(
            """{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"\"strength\":2}"}}]}}""",
        ))
        stream.receive(choice("""{"delta":{},"finish_reason":"tool_calls"}"""))
        stream.markDone()

        val call = stream.result().toolCalls.single()
        assertEquals("photo.enhance", call.command)
        assertEquals("""{"strength":2}""", call.args.toString())
    }

    @Test
    fun `a truncated tool response is not executable`() {
        val stream = OpenAiStream()
        stream.receive(choice(
            """{"delta":{"tool_calls":[{"index":0,"id":"call_1","function":{"name":"photo.enhance","arguments":"{}"}}]},"finish_reason":"length"}""",
        ))
        stream.markDone()
        assertFailsWith<LlmTransportException> { stream.result() }
    }

    @Test
    fun `only explicit summaries and proposed counts are published before tool validation`() {
        val activity = mutableListOf<ModelStreamActivity>()
        val stream = OpenAiStream { activity += it }
        stream.receive(choice("""{"delta":{"reasoning_content":"private","thought_signature":"secret"}}"""))
        stream.receive(choice("""{"delta":{"reasoning_summary":"Looking up "}}"""))
        stream.receive(choice("""{"delta":{"thought_summary":"a record."}}"""))
        stream.receive(choice(
            """{"delta":{"tool_calls":[{"index":0,"id":"id","function":{"name":"read","arguments":"{"}}]}}""",
        ))
        stream.receive(choice(
            """{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"}"}}]},"finish_reason":"tool_calls"}""",
        ))
        assertEquals(listOf(
            ModelStreamActivity.SummaryDelta("Looking up "),
            ModelStreamActivity.SummaryDelta("a record."),
            ModelStreamActivity.PreparingTools(1),
        ), activity)
        assertEquals("", stream.result().content)
        assertEquals("read", stream.result().toolCalls.single().command)
    }

    @Test
    fun `summary is bounded and cannot contaminate the streamed answer`() {
        val activity = mutableListOf<ModelStreamActivity>()
        val stream = OpenAiStream { activity += it }
        stream.receive(choice("""{"delta":{"reasoning_summary":"${"a".repeat(3000)}"}}"""))
        val answer = stream.receive(choice("""{"delta":{"content":"answer"},"finish_reason":"stop"}"""))
        assertEquals(2048, (activity.single() as ModelStreamActivity.SummaryDelta).text.length)
        assertEquals("answer", answer)
        assertEquals(answer, stream.result().content)
    }

    private fun choice(raw: String) = Json.parseToJsonElement(raw).jsonObject
}
