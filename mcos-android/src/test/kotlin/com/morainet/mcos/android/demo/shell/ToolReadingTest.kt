package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.TestMarketplace
import com.morainet.mcos.runtime.core.api.RuntimeEvent
import com.morainet.mcos.sdk.CommandResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolReadingTest {
    @Test
    fun onlyTypedValuesFromKnownToolsAreDisplayed() {
        val input = Json.parseToJsonElement("""{"ssid":"private","connected":true,"percent":500,"charging":"yes"}""")
        assertEquals("""{"connected":true}""", toolReading("sys.device.wifi", input).toString())
        assertNull(toolReading("sys.device.location", input))
        assertNull(toolReading("sys.device.battery", input))
        assertNull(toolReading("custom", input))
        assertNull(legacyReading("sys.device.battery", "sys.device.battery → {bad"))
        assertNull(legacyReading("record.latest_completed", "record.latest_completed → \"private/path\""))
    }

    @Test
    fun volumeKeepsOnlyValidStreamPercentages() {
        val input = Json.parseToJsonElement("""{"music":0,"ring":85,"alarm":100,"private":"details"}""")
        assertEquals("""{"music":0,"ring":85,"alarm":100}""", toolReading("sys.device.volume", input).toString())
        val invalid = Json.parseToJsonElement("""{"music":-1,"ring":101,"alarm":"50"}""")
        assertNull(toolReading("sys.device.volume", invalid))
    }

    @Test
    fun batteryTimelineAcceptsOnlyKnownStatesAndKeepsOldReadings() {
        val id = "sys.device.battery"
        for (status in listOf("FULLY_CHARGED", "CHARGING", "DISCHARGING", "NOT_CHARGING", "UNKNOWN")) {
            val raw = """{"percent":100,"chargeStatus":"$status"}"""
            assertEquals(status, toolReading(id, Json.parseToJsonElement(raw))?.batteryStatus()?.name)
            assertEquals(status, legacyReading(id, "$id → $raw")?.batteryStatus()?.name)
        }
        assertNull(toolReading(id, Json.parseToJsonElement("""{"chargeStatus":"arbitrary"}""")))
        assertEquals("""{"charging":true}""", legacyReading(id, """$id → {"charging":true}""").toString())
    }

    @Test
    fun repeatedStepsKeepTheirOwnReadingsAcrossRestart() = runBlocking {
        var calls = emptyList<ToolCall>()
        val tracker = ToolCallTracker { calls = it }
        val id = "sys.device.battery"
        tracker.probe(listOf(id, id)) { emit ->
            listOf(92, 93).mapIndexed { index, value ->
                emit(RuntimeEvent.StepSucceeded("run", index, id, 5))
                CommandResult.Ok(Json.parseToJsonElement("""{"percent":$value,"private":"details"}"""))
            }
        }
        val message = ChatMessage(1L, ChatRole.AGENT, "", kind = ChatMessageKind.TOOLS, toolCalls = calls)
        val old = message.copy(
            id = 2L, text = """$id → {"percent":37,"private":"details"}""",
            toolCalls = listOf(ToolCall(id, ToolStatus.SUCCEEDED)),
        )
        val store = TaskWorkspaceStore(TestMarketplace.FakeSecureStore())
        store.save(TaskWorkspace(tasks = listOf(SavedTask(FIRST_TASK_ID, messages = listOf(message, old)))))
        val restored = requireNotNull(store.load()).tasks.single().messages
        assertEquals(
            listOf("""{"percent":92}""", """{"percent":93}""", """{"percent":37}"""),
            restored.flatMap { it.toolCalls }.map { it.reading.toString() },
        )
    }
}
