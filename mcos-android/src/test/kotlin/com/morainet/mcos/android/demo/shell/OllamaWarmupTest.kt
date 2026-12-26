package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.settings.LlmVendors
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OllamaWarmupTest {
    private val local = LlmVendorUi(
        LlmVendors.ollama, model = "local:4b", endpoint = "http://127.0.0.1:18634/v1/chat/completions",
    )

    @Test
    fun onlyKeylessLocalOllamaIsEligible() {
        assertEquals(LocalModel(18634, "local:4b"), LocalModel.from(local))
        assertNull(LocalModel.from(local.copy(vendor = LlmVendors.custom)))
        assertNull(LocalModel.from(local.copy(apiKey = "test")))
        assertNull(LocalModel.from(local.copy(model = "foo:cloud")))
        for (host in listOf("10.0.2.2", "127.0.0.1@remote", "127.0.0.1.example.org")) {
            assertNull(LocalModel.from(local.copy(endpoint = local.endpoint.replace("127.0.0.1", host))))
        }
        assertNull(LocalModel.from(local.copy(endpoint = local.endpoint + "?key=test")))
    }

    @Test
    fun backgroundLoadHasNoChatPayloadOrAuthorization() = runBlocking {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 5000
            val received = async(Dispatchers.IO) {
                server.accept().use { socket ->
                    socket.soTimeout = 5000
                    val reader = socket.getInputStream().bufferedReader()
                    val headers = generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                    val length = headers.single { it.startsWith("Content-Length:", true) }.substringAfter(':').trim()
                    val body = CharArray(length.toInt()) { reader.read().toChar() }
                    socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n".encodeToByteArray())
                    headers to body.concatToString()
                }
            }
            assertTrue(LocalModel(server.localPort, "local:4b").load())
            val (headers, body) = received.await()
            assertTrue(headers.first().startsWith("POST /api/generate "))
            assertTrue(headers.none { it.startsWith("Authorization:", true) })
            assertEquals(Json.parseToJsonElement("""{"model":"local:4b","stream":false}"""), Json.parseToJsonElement(body))
        }
    }

    @Test
    fun simultaneousCallsAreCoalescedAndFailuresBackOff() = runBlocking {
        var time = 0L
        var count = 0
        val gate = CompletableDeferred<Unit>()
        val warmup = OllamaWarmup({ time }) {
            count++
            gate.await()
            if (count == 1) throw IOException("offline")
            true
        }
        val target = requireNotNull(LocalModel.from(local))
        val job = launch(start = CoroutineStart.UNDISPATCHED) { warmup.prepare(target) }
        warmup.prepare(target)
        gate.complete(Unit)
        job.join()
        warmup.prepare(target)
        assertEquals(1, count)
        time += 15000
        warmup.prepare(target)
        time += 60000
        warmup.prepare(target)
        assertEquals(2, count)
        warmup.prepare(target.copy(name = "another"))
        assertEquals(3, count)
    }
}
