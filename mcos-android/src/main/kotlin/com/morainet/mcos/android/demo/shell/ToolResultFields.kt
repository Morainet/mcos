package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.R
import com.morainet.mcos.sdk.BatteryChargeStatus
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Data only. The renderer and the response prompt consume the same fields. */
internal data class FieldText(val text: String = "", val resource: Int? = null)
internal data class ToolResultField(
    val label: Int,
    val value: FieldText,
    val notes: List<FieldText>,
    val sources: List<String>,
)

internal fun resultFields(calls: List<ToolCall>): List<ToolResultField> {
    if (calls.any { it.status.active }) return emptyList()
    return calls.associateBy { it.commandId }.values.mapNotNull { call ->
        if (call.status != ToolStatus.SUCCEEDED) return@mapNotNull null
        val reading = call.reading ?: return@mapNotNull null
        // Reuse the allowlist for live, restored and legacy observations. Never show arbitrary JSON.
        val data = toolReading(call.commandId, reading) ?: return@mapNotNull null
        fun raw(key: String) = (data[key] as? JsonPrimitive)?.content
        fun flag(key: String) = (data[key] as? JsonPrimitive)?.booleanOrNull
        fun percent(key: String) = raw(key)?.let { FieldText("$it%") }
        fun field(label: Int, value: FieldText, vararg notes: FieldText?) =
            ToolResultField(label, value, notes.filterNotNull(), data.keys.map { "${call.commandId}.$it" })
        when (call.commandId) {
            "sys.device.battery" -> {
                val status = when (data.batteryStatus()) {
                    BatteryChargeStatus.CHARGING -> R.string.reading_charging
                    BatteryChargeStatus.FULLY_CHARGED -> R.string.reading_full
                    BatteryChargeStatus.DISCHARGING -> R.string.reading_unplugged
                    BatteryChargeStatus.NOT_CHARGING -> R.string.reading_not_charging
                    BatteryChargeStatus.UNKNOWN -> R.string.reading_charge_unknown
                    null -> flag("charging")?.let { if (it) R.string.reading_plugged else R.string.reading_unplugged }
                }?.let { FieldText(resource = it) }
                val temp = raw("temperatureC")?.let { FieldText("$it °C") }
                val level = percent("percent")
                when {
                    level != null -> field(R.string.device_battery, level, status, temp)
                    status != null -> field(R.string.tool_field_charge, status, temp)
                    temp != null -> field(R.string.tool_field_temperature, temp)
                    else -> null
                }
            }
            "sys.device.screen" -> field(
                R.string.device_resolution, FieldText("${raw("widthPx")} × ${raw("heightPx")} px"),
            )
            "sys.device.volume" -> {
                val music = percent("music")
                val alarm = raw("alarm")?.let { FieldText(it, R.string.reading_alarm) }
                when {
                    music != null -> field(R.string.device_media_volume, music,
                        raw("ring")?.let { FieldText(it, R.string.reading_ring) }, alarm)
                    "ring" in data -> field(R.string.tool_field_ring, checkNotNull(percent("ring")), alarm)
                    else -> percent("alarm")?.let { field(R.string.tool_field_alarm, it) }
                }
            }
            "sys.device.wifi" -> field(R.string.tool_field_wifi, FieldText(resource =
                if (flag("connected") == true) R.string.reading_connected else R.string.reading_offline))
            "record.latest_completed" -> raw("record")?.let { field(R.string.tool_field_record, FieldText(it)) }
            else -> null
        }
    }
}
