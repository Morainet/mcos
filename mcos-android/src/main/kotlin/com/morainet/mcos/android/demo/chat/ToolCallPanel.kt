package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.ToolCall
import com.morainet.mcos.android.demo.shell.ToolStatus
import com.morainet.mcos.android.demo.shell.titleResource

@Composable
internal fun toolHeadline(calls: List<ToolCall>): String {
    val current = calls.firstOrNull { it.status == ToolStatus.APPROVAL } ?: calls.lastOrNull { it.status.active }
    val issue = calls.firstOrNull { it.status == ToolStatus.FAILED } ?: calls.lastOrNull { it.status != ToolStatus.SUCCEEDED }
    return when {
        current != null -> stringResource(R.string.tools_current, current.statusLabel(), current.title())
        issue != null -> stringResource(R.string.tools_current, issue.statusLabel(), issue.title())
        calls.size > 1 -> stringResource(R.string.reply_tool_progress, calls.size)
        else -> stringResource(R.string.tool_done, calls.single().title())
    }
}

@Composable
internal fun ToolStep(call: ToolCall) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(McosSpace.md)) {
        StatusIcon(call.status)
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(McosSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(call.title(), Modifier.weight(1f), style = type.titleSmall, color = colors.onSurface)
            Text(
                call.statusLabel(), style = type.labelMedium,
                color = if (call.status == ToolStatus.FAILED) colors.error else colors.onSurfaceVariant,
            )
            call.durationMs?.let { Text(elapsed(it), style = type.bodySmall, color = colors.onSurfaceVariant) }
        }
    }
}

@Composable
private fun StatusIcon(status: ToolStatus) {
    val palette = MaterialTheme.colorScheme
    val size = Modifier.size(18.dp)
    when (status) {
        ToolStatus.RUNNING -> CircularProgressIndicator(size, strokeWidth = 2.dp)
        ToolStatus.APPROVAL -> Icon(Icons.Outlined.Schedule, null, size, tint = palette.primary)
        ToolStatus.SUCCEEDED -> Icon(Icons.Default.CheckCircle, null, size, tint = palette.tertiary)
        ToolStatus.FAILED -> Icon(Icons.Outlined.ErrorOutline, null, size, tint = palette.error)
        else -> Icon(Icons.Outlined.Block, null, size, tint = palette.onSurfaceVariant)
    }
}

@Composable
private fun ToolCall.title(): String = stringResource(titleResource())

@Composable
private fun ToolCall.statusLabel(): String = when (status) {
    ToolStatus.RUNNING -> if (percent == null) stringResource(R.string.tools_running)
        else stringResource(R.string.tools_progress, percent)
    ToolStatus.APPROVAL -> stringResource(R.string.tools_approval)
    ToolStatus.SUCCEEDED -> stringResource(R.string.tools_succeeded)
    ToolStatus.FAILED -> stringResource(R.string.tools_failed)
    ToolStatus.DECLINED -> stringResource(R.string.tools_declined)
    ToolStatus.CANCELLED -> stringResource(R.string.tools_cancelled)
    ToolStatus.INTERRUPTED -> stringResource(R.string.tools_interrupted)
}
