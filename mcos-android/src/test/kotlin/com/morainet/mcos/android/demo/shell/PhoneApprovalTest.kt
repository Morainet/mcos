package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.runtime.core.api.ExecuteRequest
import com.morainet.mcos.runtime.core.api.Payload
import com.morainet.mcos.runtime.core.api.RuntimeEvent
import com.morainet.mcos.runtime.core.api.Source
import com.morainet.mcos.runtime.core.ir.ExecutionIr
import com.morainet.mcos.runtime.core.ir.IrInvoke
import com.morainet.mcos.runtime.core.parse.DslParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneApprovalTest {
    private fun target(name: String) = ExecutionIr.Invoke(
        IrInvoke(id = "phone.open", args = buildJsonObject { put("label", name) }),
    )
    private val ir = target("Calculator")
    private val event = RuntimeEvent.ConfirmationNeeded("run", "phone.open", "Control", "control")

    private fun bound(actual: ExecutionIr = ir) = requireNotNull(PhoneApproval.preview(ir)).apply {
        bind(ExecuteRequest(Source.CHAT, Payload.IrJson(Json.parseToJsonElement(DslParser.toJson(actual)))), "run")
    }

    @Test fun userDecisionAppliesOnlyOnce() {
        val approval = bound()
        assertTrue(approval.consume(event))
        assertFalse(approval.consume(event))
    }

    @Test fun changedCommandRunOrPermissionsRequiresAnotherDecision() {
        assertFalse(bound(target("Clock")).consume(event))
        assertFalse(bound().consume(event.copy(runId = "other")))
        assertFalse(bound().consume(event.copy(commandId = "phone.volume")))
        assertFalse(bound().consume(event.copy(sideEffectClass = "write")))
        assertFalse(bound().consume(event.copy(missingPermissions = listOf("extra"))))
    }
}
