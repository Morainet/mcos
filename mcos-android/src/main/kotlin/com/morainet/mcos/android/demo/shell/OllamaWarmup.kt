package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.settings.LlmVendors
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** No prompts, credentials or vendor health probes. Only an explicitly selected local Ollama. */
internal data class LocalModel(val port: Int, val name: String) {
    companion object {
        fun from(row: LlmVendorUi): LocalModel? {
            if (row.vendor.id != LlmVendors.ollama.id || !row.usable || row.apiKey.isNotBlank()) return null
            val uri = runCatching { URI(row.endpoint.trim()) }.getOrNull() ?: return null
            if (uri.port !in 1..65535 || uri.toString() != "http://127.0.0.1:${uri.port}/v1/chat/completions") {
                return null
            }
            val name = row.model.trim()
            if (name.endsWith(":cloud", true) || name.endsWith("-cloud", true)) return null
            return LocalModel(uri.port, name)
        }
    }

    suspend fun load(): Boolean = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("model", name)
            put("stream", false)
        }.toString().encodeToByteArray()
        val url = URI("http://127.0.0.1:$port/api/generate").toURL()
        val connection = url.openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 1500
            connection.readTimeout = 15000
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
            connection.responseCode == 200
        } finally {
            connection.disconnect()
        }
    }
}

/** Called on the main dispatcher. A chat request never waits on this job. */
internal class OllamaWarmup(
    private val now: () -> Long = { TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) },
    private val load: suspend (LocalModel) -> Boolean = LocalModel::load,
) {
    private var last: LocalModel? = null
    private var retryAt = 0L
    private var busy = false

    suspend fun prepare(model: LocalModel) {
        if (busy || (model == last && now() < retryAt)) return
        busy = true
        last = model
        var loaded = false
        try {
            loaded = load(model)
        } catch (_: IOException) {
            // A disconnected USB cable should not interrupt chat.
        } catch (_: SecurityException) {
            // Respect the host network policy.
        } finally {
            retryAt = now() + if (loaded) 240_000L else 15_000L
            busy = false
        }
    }
}
