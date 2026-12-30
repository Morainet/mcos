package com.morainet.mcos.android.demo.screen

import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

internal data class ScreenEvent(
    val title: String,
    val location: String,
    val start: Long,
    val end: Long?,
    val reminderMinutes: Int? = null,
) {
    companion object {
        fun parse(answer: String, zone: ZoneId): ScreenEvent? = runCatching {
            val text = answer.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val data = Json.parseToJsonElement(text) as JsonObject
            require(data.keys.all { it in setOf("title", "location", "start", "end", "reminderMinutes") })
            fun field(key: String): String {
                val value = data[key] ?: return ""
                require(value is JsonPrimitive && value.isString)
                require(value.content.length <= 180 && value.content.none { it.isISOControl() || it in '\u202a'..'\u202e' })
                return value.content.trim()
            }
            val title = field("title").also { require(it.isNotBlank()) }
            val start = ModelDateTime.millis(field("start"), zone)
            val end = field("end").takeIf { it.isNotBlank() }?.let { ModelDateTime.millis(it, zone) }
            require(end == null || end > start)
            val reminder = data["reminderMinutes"]?.let {
                require(it is JsonPrimitive && !it.isString)
                requireNotNull(it.intOrNull).also { minutes -> require(minutes in 0..40320) }
            }
            ScreenEvent(title, field("location"), start, end, reminder)
        }.getOrNull()
    }
}
