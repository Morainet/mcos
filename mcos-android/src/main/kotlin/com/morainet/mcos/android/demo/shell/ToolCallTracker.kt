package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.runtime.core.api.RuntimeEvent
import com.morainet.mcos.sdk.CommandResult
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject

enum class ToolStatus {
    RUNNING, APPROVAL, SUCCEEDED, FAILED, DECLINED, CANCELLED, INTERRUPTED;

    val active: Boolean get() = this == RUNNING || this == APPROVAL
}

/** Display metadata only. Parameters, raw runtime errors and artifact URIs stay out of the trace. */
data class ToolCall(
    val commandId: String,
    val status: ToolStatus,
    val durationMs: Long? = null,
    val percent: Int? = null,
    val reading: JsonObject? = null,
)

/** One agent work segment. Runtime indices restart at zero for each execution. */
internal class ToolCallTracker(private val publish: (List<ToolCall>) -> Unit) {
    private var calls = emptyList<ToolCall>()
    fun displayedFields(): List<String> = resultFields(calls).flatMap { it.sources }

    var lastProbeFailed = false
        private set
    private val steps = mutableMapOf<Pair<String, Int>, Int>()

    private fun update(next: List<ToolCall>) {
        if (calls == next) return
        calls = next
        publish(next)
    }

    suspend fun probe(
        ids: List<String>,
        execute: suspend ((RuntimeEvent) -> Unit) -> List<CommandResult>,
    ): List<CommandResult> {
        val initial = calls.size
        val results = try {
            execute(::event)
        } catch (cancelled: CancellationException) {
            finish(ToolStatus.CANCELLED)
            throw cancelled
        } catch (failure: Exception) {
            finish(ToolStatus.FAILED)
            throw failure
        }
        lastProbeFailed = results.size != ids.size || results.any { it is CommandResult.Err }
        if (initial == calls.size && ids.isNotEmpty() && lastProbeFailed) {
            // Rejection before the first step applies to the whole batch.
            update(calls + ToolCall(ids.singleOrNull().orEmpty(), ToolStatus.FAILED))
        }
        // Bind a result to its executed step, including repeated calls to the same tool.
        if (calls.size > initial && calls.drop(initial).map { it.commandId } == ids.take(calls.size - initial)) {
            update(calls.mapIndexed { index, call ->
                val offset = index - initial
                val result = results.getOrNull(offset) as? CommandResult.Ok
                if (result != null && call.status == ToolStatus.SUCCEEDED && ids.getOrNull(offset) == call.commandId) {
                    call.copy(reading = toolReading(call.commandId, result.value))
                } else call
            })
        }
        return results
    }

    private fun step(runId: String, index: Int, call: ToolCall) {
        val slot = steps.getOrPut(runId to index) { calls.size }
        if (slot == calls.size) {
            update(calls + call)
        } else if (calls[slot].status.active) {
            update(calls.toMutableList().apply { set(slot, call) })
        }
    }

    private fun changeActive(runId: String, commandId: String? = null, change: (ToolCall) -> ToolCall) {
        val slots = steps.filterKeys { it.first == runId }.values.toSet()
        update(calls.mapIndexed { i, call ->
            if (i in slots && call.status.active && (commandId == null || call.commandId == commandId)) {
                change(call)
            } else call
        })
    }

    fun decision(request: RuntimeEvent.ConfirmationNeeded, approved: Boolean) {
        changeActive(request.runId, request.commandId) {
            it.copy(status = if (approved) ToolStatus.RUNNING else ToolStatus.DECLINED)
        }
    }

    fun event(event: RuntimeEvent) {
        when (event) {
            is RuntimeEvent.StepStarted ->
                step(event.runId, event.stepIndex, ToolCall(event.commandId, ToolStatus.RUNNING))
            is RuntimeEvent.ConfirmationNeeded -> changeActive(event.runId, event.commandId) {
                it.copy(status = ToolStatus.APPROVAL, percent = null)
            }
            is RuntimeEvent.Progress -> {
                // Progress has no step index. Attribute it only if the run has one active step.
                val percent = event.percent?.takeIf { it in 0..100 } ?: return
                val active = steps.count { (key, i) -> key.first == event.runId && calls[i].status.active }
                if (active == 1) changeActive(event.runId) { it.copy(percent = percent) }
            }
            is RuntimeEvent.StepSucceeded -> step(
                event.runId, event.stepIndex,
                ToolCall(event.commandId, ToolStatus.SUCCEEDED, event.durationMs.coerceAtLeast(0)),
            )
            is RuntimeEvent.StepFailed ->
                step(event.runId, event.stepIndex, ToolCall(event.commandId, ToolStatus.FAILED))
            is RuntimeEvent.RunCancelled -> changeActive(event.runId) { it.copy(status = ToolStatus.CANCELLED, percent = null) }
            is RuntimeEvent.RunFailed -> changeActive(event.runId) { it.copy(status = ToolStatus.FAILED, percent = null) }
            is RuntimeEvent.RunSucceeded -> changeActive(event.runId) { it.copy(status = ToolStatus.SUCCEEDED, percent = null) }
            else -> Unit
        }
    }

    fun finish(status: ToolStatus = ToolStatus.INTERRUPTED) {
        update(calls.map { if (it.status.active) it.copy(status = status, percent = null) else it })
    }
}
