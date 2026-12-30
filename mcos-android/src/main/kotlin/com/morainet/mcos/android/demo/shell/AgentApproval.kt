package com.morainet.mcos.android.demo.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.McosWarningColor
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.runtime.core.api.RuntimeEvent

@Composable
internal fun PlanApproval(preview: String, phoneId: String?, onDecision: (Boolean) -> Unit) {
    ApprovalDialog(
        icon = Icons.AutoMirrored.Outlined.FactCheck,
        title = stringResource(R.string.approval_plan),
        description = stringResource(phoneWarning(phoneId) ?: R.string.approval_plan_detail),
        detail = preview,
        confirm = stringResource(R.string.approval_execute),
        onDecision = onDecision,
    )
}

@Composable
internal fun ActionApproval(
    request: RuntimeEvent.ConfirmationNeeded,
    inspectionId: String?,
    phonePlan: String?,
    onDecision: (Boolean) -> Unit,
) {
    key(request.runId, request.commandId) {
        val export = inspectionId != null && request.commandId == "record.export"
        val phoneWarning = phoneWarning(request.commandId)
        val destructive = request.sideEffectClass == "destructive"
        ApprovalDialog(
            icon = when {
                destructive -> Icons.Outlined.Warning
                export -> Icons.Outlined.Description
                else -> Icons.Outlined.Shield
            },
            title = stringResource(if (export) R.string.approval_export else R.string.approval_action),
            description = when {
                export -> stringResource(R.string.approval_export_detail)
                phoneWarning != null -> stringResource(phoneWarning)
                else -> request.reason
            },
            detail = when {
                export -> stringResource(R.string.approval_record, inspectionId.orEmpty())
                phoneWarning != null && phonePlan != null -> phonePlan
                else -> request.commandId
            },
            confirm = stringResource(if (export) R.string.approval_export_button else R.string.approval_allow),
            risk = if (phoneWarning != null) stringResource(R.string.control_title)
                else request.sideEffectClass?.takeUnless { export && it == "write" },
            permissions = request.missingPermissions,
            destructive = destructive,
            onDecision = onDecision,
        )
    }
}

@Composable
private fun ApprovalDialog(
    icon: ImageVector,
    title: String,
    description: String,
    detail: String,
    confirm: String,
    onDecision: (Boolean) -> Unit,
    risk: String? = null,
    permissions: List<String> = emptyList(),
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val accent = if (destructive) colors.error else colors.primary
    AlertDialog(
        onDismissRequest = { onDecision(false) },
        containerColor = colors.surface,
        icon = { Icon(icon, contentDescription = null, tint = accent) },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(McosSpace.lg),
            ) {
                if (risk != null) {
                    Text(
                        stringResource(R.string.approval_risk, risk),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (destructive) colors.error else McosWarningColor,
                    )
                }
                Text(description, style = MaterialTheme.typography.bodyMedium)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(McosRadius.md),
                    color = colors.surfaceVariant,
                ) {
                    SelectionContainer {
                        Text(
                            detail, Modifier.padding(McosSpace.lg),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface,
                        )
                    }
                }
                if (permissions.isNotEmpty()) {
                    Text(
                        stringResource(R.string.approval_permissions, permissions.joinToString(", ")),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecision(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (destructive) colors.onError else colors.onPrimary,
                ),
            ) { Text(confirm) }
        },
        dismissButton = {
            TextButton(onClick = { onDecision(false) }) {
                Text(stringResource(R.string.approval_deny), color = colors.onSurface)
            }
        },
    )
}

private fun phoneWarning(id: String?) = when (id) {
    "phone.open" -> R.string.control_open_warning
    "phone.volume", "phone.adjust_volume" -> R.string.control_volume_warning
    "phone.brightness", "phone.adjust_brightness" -> R.string.control_light_warning
    else -> null
}
