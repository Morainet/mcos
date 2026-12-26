package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.sdk.BatteryChargeStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

internal fun JsonObject.batteryStatus(): BatteryChargeStatus? {
    val name = (this["chargeStatus"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    return BatteryChargeStatus.entries.firstOrNull { it.name == name }
}

/** Small, locale-independent values for the timeline. Never copy arbitrary output, file paths or SSIDs. */
internal fun toolReading(id: String, result: JsonElement): JsonObject? {
    val fields = result as? JsonObject
    fun primitive(key: String) = (fields?.get(key) as? JsonPrimitive)?.takeUnless { it.isString }
    fun number(key: String, range: IntRange) = primitive(key)?.intOrNull?.takeIf { it in range }
    return buildJsonObject {
        when (id) {
            "sys.device.battery" -> {
                number("percent", 0..100)?.let { put("percent", it) }
                fields?.batteryStatus()?.let { put("chargeStatus", it.name) }
                primitive("charging")?.booleanOrNull?.let { put("charging", it) }
                number("temperatureC", -100..150)?.let { put("temperatureC", it) }
            }
            "sys.device.wifi" -> primitive("connected")?.booleanOrNull?.let { put("connected", it) }
            "sys.device.screen" -> {
                val width = number("widthPx", 1..100000)
                val height = number("heightPx", 1..100000)
                if (width != null && height != null) {
                    put("widthPx", width)
                    put("heightPx", height)
                }
            }
            "sys.device.volume" -> for (stream in listOf("music", "ring", "alarm")) {
                number(stream, 0..100)?.let { put(stream, it) }
            }
            "record.latest_completed" -> {
                val value = (fields?.get("record") ?: result) as? JsonPrimitive
                value?.contentOrNull?.takeIf { it.matches(Regex("[a-zA-Z0-9_-]{1,48}")) }?.let { put("record", it) }
            }
        }
    }.takeIf { it.isNotEmpty() }
}

/** Older encrypted transcripts stored a flattened observation. Only accept unambiguous matches. */
internal fun legacyReading(id: String, text: String): JsonObject? {
    val prefix = "$id → "
    val line = text.lineSequence().singleOrNull { it.startsWith(prefix) } ?: return null
    if (line.length > 4096) return null
    val value = runCatching { Json.parseToJsonElement(line.removePrefix(prefix)) }.getOrNull() ?: return null
    return toolReading(id, value)
}
