package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.control.PhoneTool
import com.morainet.mcos.runtime.core.api.ExecuteRequest
import com.morainet.mcos.runtime.core.api.Payload
import com.morainet.mcos.runtime.core.api.RuntimeEvent
import com.morainet.mcos.runtime.core.api.Source
import com.morainet.mcos.runtime.core.ir.ExecutionIr
import com.morainet.mcos.runtime.core.parse.DslParser
import kotlinx.serialization.json.Json

/** One explicit plan decision, bound to the exact arguments and first matching runtime run. */
internal class PhoneApproval private constructor(val tool: PhoneTool, private val payload: Payload.IrJson) {
    private var run: String? = null
    private var used = false

    fun bind(request: ExecuteRequest, runId: String) {
        if (used || run != null || request.source != Source.CHAT || request.dryRun || request.payload != payload) {
            used = true
        } else {
            run = runId
        }
    }

    fun consume(event: RuntimeEvent.ConfirmationNeeded): Boolean {
        if (used) return false
        used = true
        return run == event.runId && event.commandId == tool.id &&
            event.sideEffectClass == "control" && event.missingPermissions.isEmpty()
    }

    companion object {
        fun preview(ir: ExecutionIr): PhoneApproval? {
            val step = (ir as? ExecutionIr.Invoke)?.invoke ?: return null
            val tool = PhoneTool.entries.singleOrNull { it.id == step.id && it.decode(step.args) != null }
                ?: return null
            return PhoneApproval(tool, Payload.IrJson(Json.parseToJsonElement(DslParser.toJson(ir))))
        }
    }
}
