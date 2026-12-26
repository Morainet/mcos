package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.TestMarketplace
import com.morainet.mcos.runtime.core.api.RuntimeEvent
import com.morainet.mcos.sdk.CommandResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallTrackerTest {
    private var calls = emptyList<ToolCall>()
    private val tracker = ToolCallTracker { calls = it }

    @Test
    fun repeatedCommandsUseRunAndIndexAndIgnoreReplayedEvents() {
        tracker.event(RuntimeEvent.StepStarted("a", 0, "read"))
        tracker.event(RuntimeEvent.Progress("a", 42, "private detail"))
        assertEquals(ToolCall("read", ToolStatus.RUNNING, percent = 42), calls.single())
        tracker.event(RuntimeEvent.StepSucceeded("a", 0, "read", 100))
        tracker.event(RuntimeEvent.StepStarted("a", 0, "read"))
        tracker.event(RuntimeEvent.StepStarted("a", 1, "read"))
        tracker.event(RuntimeEvent.StepFailed("a", 1, "read", "private detail"))
        tracker.event(RuntimeEvent.StepSucceeded("b", 0, "read", 7))
        assertEquals(
            listOf(
                ToolCall("read", ToolStatus.SUCCEEDED, 100),
                ToolCall("read", ToolStatus.FAILED),
                ToolCall("read", ToolStatus.SUCCEEDED, 7),
            ),
            calls,
        )
    }

    @Test
    fun cancellationOnlyChangesActiveStepsOfThatRun() {
        tracker.event(RuntimeEvent.StepStarted("a", 0, "read"))
        tracker.event(RuntimeEvent.StepStarted("a", 1, "fetch"))
        tracker.event(RuntimeEvent.StepStarted("b", 0, "other"))
        tracker.event(RuntimeEvent.Progress("a", 35, null))
        assertTrue(calls.none { it.percent != null })
        tracker.event(RuntimeEvent.RunCancelled("a"))
        tracker.finish()
        assertEquals(listOf(ToolStatus.CANCELLED, ToolStatus.CANCELLED, ToolStatus.INTERRUPTED), calls.map { it.status })
    }

    @Test
    fun probeIsExecutedOnceAndOnlyReturnedStepsAreReported() = runBlocking {
        val results = listOf(CommandResult.Ok(JsonNull), CommandResult.Err("failure", "private detail"))
        var count = 0
        val returned = tracker.probe(listOf("read", "fetch", "skipped")) { emit ->
            count++
            emit(RuntimeEvent.StepStarted("p", 0, "read"))
            assertEquals(ToolStatus.RUNNING, calls.single().status)
            emit(RuntimeEvent.StepSucceeded("p", 0, "read", 5))
            emit(RuntimeEvent.StepStarted("p", 1, "fetch"))
            emit(RuntimeEvent.StepFailed("p", 1, "fetch", "private detail"))
            results
        }
        assertSame(results, returned)
        assertEquals(1, count)
        assertEquals(listOf(ToolCall("read", ToolStatus.SUCCEEDED, 5), ToolCall("fetch", ToolStatus.FAILED)), calls)
        assertTrue(tracker.lastProbeFailed)
    }

    @Test
    fun preflightRejectionDoesNotBlameFirstCommand() = runBlocking {
        tracker.probe(listOf("read", "invalid")) { listOf(CommandResult.Err("invalid", "private detail")) }
        assertEquals(ToolCall("", ToolStatus.FAILED), calls.single())
    }

    @Test
    fun cancelledProbeRethrowsAndClosesItsEntry() = runBlocking {
        val cancelled = CancellationException("stop")
        val result = runCatching {
            tracker.probe(listOf("read")) { emit ->
                emit(RuntimeEvent.StepStarted("p", 0, "read"))
                throw cancelled
            }
        }
        assertSame(cancelled, result.exceptionOrNull())
        assertEquals(ToolCall("read", ToolStatus.CANCELLED), calls.single())
    }

    @Test
    fun savedStepsRestoreWithoutStaleProgressOrApprovals() = runBlocking {
        val store = TaskWorkspaceStore(TestMarketplace.FakeSecureStore())
        val message = ChatMessage(
            1L, ChatRole.AGENT, "Observation", kind = ChatMessageKind.TOOLS,
            toolCalls = listOf(
                ToolCall("read", ToolStatus.SUCCEEDED, 12),
                ToolCall("inspect", ToolStatus.RUNNING, percent = 50),
                ToolCall("export", ToolStatus.APPROVAL),
                ToolCall("remove", ToolStatus.DECLINED),
            ),
        )
        val task = SavedTask(FIRST_TASK_ID, messages = listOf(message), unfinished = true)
        store.save(TaskWorkspace(tasks = listOf(task)))
        val restored = requireNotNull(store.load()).tasks.single()
        assertTrue(restored.matches("INSPECT"))
        val trace = restored.messages.single()
        assertFalse(trace.useAsContext)
        assertEquals(ChatMessageKind.TOOLS, trace.kind)
        assertEquals("Observation", trace.text)
        assertEquals(
            listOf(
                ToolCall("read", ToolStatus.SUCCEEDED, 12),
                ToolCall("inspect", ToolStatus.INTERRUPTED),
                ToolCall("export", ToolStatus.INTERRUPTED),
                ToolCall("remove", ToolStatus.DECLINED),
            ),
            trace.toolCalls,
        )
    }
}
