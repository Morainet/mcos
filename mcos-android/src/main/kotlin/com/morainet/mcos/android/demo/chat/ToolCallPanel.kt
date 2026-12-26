package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.morainet.mcos.android.demo.shell.batteryStatus
import com.morainet.mcos.sdk.BatteryChargeStatus
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

@Composable
internal fun toolHeadline(calls: List<ToolCall>): String {
    val current = calls.firstOrNull { it.status == ToolStatus.APPROVAL } ?: calls.lastOrNull { it.status.active }
    val issue = calls.firstOrNull { it.status == ToolStatus.FAILED } ?: calls.lastOrNull { it.status != ToolStatus.SUCCEEDED }
    return when {
        current != null -> stringResource(R.string.tools_current, current.statusLabel(), current.title())
        issue != null -> stringResource(R.string.tools_current, issue.statusLabel(), issue.title())
        calls.size > 1 -> stringResource(R.string.reply_tool_progress, calls.size)
        else -> when (calls.single().commandId) {
            "sys.device.battery" -> stringResource(R.string.reply_read_done)
            "record.latest_completed" -> stringResource(R.string.reply_record_done)
            else -> stringResource(R.string.tool_done, calls.single().title())
        }
    }
}

@Composable
internal fun ToolStep(call: ToolCall) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(McosSpace.md)) {
        StatusIcon(call.status)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(McosSpace.xs)) {
            Row(
                Modifier.fillMaxWidth(),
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
            call.detail()?.let { Text(it, style = type.bodyMedium, color = colors.onSurfaceVariant) }
        }
    }
}

@Composable
internal fun ToolCall.detail(): String? {
    val fields = reading ?: return null
    fun value(key: String) = fields[key] as? JsonPrimitive
    return when (commandId) {
        "sys.device.battery" -> listOfNotNull(
            value("percent")?.let { "${it.content}%" },
            when (fields.batteryStatus()) {
                BatteryChargeStatus.CHARGING -> stringResource(R.string.reading_charging)
                BatteryChargeStatus.FULLY_CHARGED -> stringResource(R.string.reading_full)
                BatteryChargeStatus.DISCHARGING -> stringResource(R.string.reading_unplugged)
                BatteryChargeStatus.NOT_CHARGING -> stringResource(R.string.reading_not_charging)
                BatteryChargeStatus.UNKNOWN -> stringResource(R.string.reading_charge_unknown)
                null -> value("charging")?.booleanOrNull?.let {
                    stringResource(if (it) R.string.reading_plugged else R.string.reading_unplugged)
                }
            },
            value("temperatureC")?.let { "${it.content} °C" },
        ).joinToString("  ·  ")
        "sys.device.screen" -> "${value("widthPx")} × ${value("heightPx")} px"
        "sys.device.wifi" -> value("connected")?.booleanOrNull?.let {
            stringResource(if (it) R.string.reading_connected else R.string.reading_offline)
        }
        "sys.device.volume" -> listOfNotNull(
            value("music")?.let { stringResource(R.string.reading_music, it.content) },
            value("ring")?.let { stringResource(R.string.reading_ring, it.content) },
            value("alarm")?.let { stringResource(R.string.reading_alarm, it.content) },
        ).joinToString("  ·  ")
        "record.latest_completed" -> value("record")?.let { stringResource(R.string.reading_record, it.content) }
        else -> null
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
private fun ToolCall.title(): String = stringResource(when (commandId) {
    "record.latest_completed" -> R.string.tools_find_record
    "record.export" -> R.string.tools_export
    "adb.inspect_mcos" -> R.string.tools_inspect
    "" -> R.string.tools_batch
    "sys.device.battery" -> R.string.tool_battery
    "sys.device.volume" -> R.string.tool_volume
    "sys.device.wifi" -> R.string.tool_wifi
    "sys.device.screen" -> R.string.tool_screen
    "sys.device.location" -> R.string.tool_location
    "sys.device.brightness" -> R.string.tool_brightness
    "file.list" -> R.string.tool_list
    "file.search" -> R.string.tool_search
    "file.stat" -> R.string.tool_stat
    "file.read", "file.read_granted" -> R.string.tool_read
    "file.write" -> R.string.tool_write
    "file.delete" -> R.string.tool_delete
    "file.pick" -> R.string.tool_pick
    "photo.search" -> R.string.tool_photos
    "photo.compress" -> R.string.tool_compress
    "camera.capture" -> R.string.tool_camera
    "camera.scan" -> R.string.tool_scan
    "sys.notify" -> R.string.tool_notify
    "sys.share" -> R.string.tool_share
    "sys.clipboard" -> R.string.tool_clipboard
    "sys.openUrl" -> R.string.tool_url
    "sys.intent.start" -> R.string.tool_intent
    "sys.vibrate" -> R.string.tool_vibrate
    "sys.event.emit" -> R.string.tool_event
    "hello.world" -> R.string.tool_hello
    else -> R.string.tool_other
})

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
