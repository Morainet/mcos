package com.morainet.mcos.android.demo.control

import android.content.Context
import com.morainet.mcos.sdk.CommandHandler
import com.morainet.mcos.sdk.CommandManifestEntry
import com.morainet.mcos.sdk.CommandResult
import com.morainet.mcos.sdk.ExecutionContext
import com.morainet.mcos.sdk.HostServices
import com.morainet.mcos.sdk.McosPlugin
import com.morainet.mcos.sdk.PluginManifest
import com.morainet.mcos.sdk.ProviderInfo
import com.morainet.mcos.sdk.SideEffectClass
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/** The planner supplies data only. No component names, shell commands or arbitrary intents. */
internal enum class PhoneTool(val id: String, val description: String) {
    OPEN("phone.open", "Launch an app by its exact display name (e.g. 计算器 or Calculator), or open a system " +
        "settings page: settings, bluetooth, wifi, network, display, sound, apps. Does not toggle switches."),
    VOLUME("phone.volume", "Set media volume to an absolute percentage from 0 to 100. Not alarm or ringtone."),
    BRIGHTNESS("phone.brightness", "Set manual display brightness by percentage (5 to 100). Disables auto brightness."),
    VOLUME_DELTA("phone.adjust_volume", "Change media volume by signed native steps (-10 to 10, nonzero). Use +1 or -1 for a little."),
    LIGHT_DELTA("phone.adjust_brightness", "Change brightness by signed percentage points (-100 to 100, nonzero). Use +10 or -10 for a little. Disables auto brightness.");

    private val relative get() = this == VOLUME_DELTA || this == LIGHT_DELTA
    private val field get() = if (this == OPEN) "label" else if (relative) "delta" else "percent"
    private val maximum get() = if (this == VOLUME_DELTA) 10 else 100
    private val minimum get() = if (relative) -maximum else if (this == BRIGHTNESS) 5 else 0

    fun entry() = CommandManifestEntry(
        id = id, version = "1.0.0", title = id, description = description,
        sideEffectClass = SideEffectClass.control,
        inputSchema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put(field, buildJsonObject {
                    if (this@PhoneTool == OPEN) {
                        put("type", "string")
                        put("maxLength", 48)
                    } else {
                        put("type", "integer")
                        put("minimum", minimum)
                        put("maximum", maximum)
                    }
                })
            })
            put("required", buildJsonArray { add(JsonPrimitive(field)) })
            put("additionalProperties", false)
        },
    )

    fun decode(args: JsonObject): PhoneCommand? {
        if (args.size != 1) return null
        val input = args[field] as? JsonPrimitive ?: return null
        if (this == OPEN) {
            val label = input.content.trim()
            if (!input.isString || !label.matches(Regex("[\\p{L}0-9][\\p{L}0-9 ._-]{0,47}"))) return null
            return PhoneCommand.Open(label)
        }
        val percent = input.intOrNull ?: return null
        if (input.isString || percent !in minimum..maximum) return null
        if (relative) return if (percent == 0) null else PhoneCommand.Adjust(this == LIGHT_DELTA, percent)
        return PhoneCommand.Level(this == BRIGHTNESS, percent)
    }
}

internal class PhonePlugin(private val context: Context) : McosPlugin {
    override val manifest = PluginManifest(
        id = "mcos.phone", name = "Phone controls", version = "1.0.0", minRuntimeVersion = "0.0.6",
        description = "User-confirmed local Android operations",
        provider = ProviderInfo("MCOS", "https://github.com/Morainet/mcos"),
        entry = PhonePlugin::class.java.name,
        commands = PhoneTool.entries.map { it.entry() },
    )
    override suspend fun onLoad(services: HostServices) {}
    override suspend fun onUnload() {}

    override fun handlers(): Map<String, CommandHandler> = PhoneTool.entries.associate { tool ->
        tool.id to object : CommandHandler {
            override suspend fun invoke(ctx: ExecutionContext): CommandResult {
                val command = (ctx.args as? JsonObject)?.let(tool::decode)
                    ?: return CommandResult.Err("INVALID_ARGUMENT", "Invalid phone action")
                val result = PhoneControlEngine(context, ctx.services.deviceInfo).execute(command)
                return if (result.success) CommandResult.Ok(JsonPrimitive(result.message))
                else CommandResult.Err("PHONE_ACTION_FAILED", result.message)
            }
        }
    }
}
