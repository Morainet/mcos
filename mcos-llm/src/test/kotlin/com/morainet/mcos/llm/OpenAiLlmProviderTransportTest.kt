package com.morainet.mcos.llm

import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.*

/**
 * Verifies the pluggable [LlmHttpTransport] abstraction:
 * - [OpenAiLlmProvider] maps transport responses/failures to typed errors;
 * - the JVM default [JdkLlmHttpTransport] performs a real HTTP round-trip
 *   with the expected Authorization header and JSON body.
 */
class OpenAiLlmProviderTransportTest {

    private val config = LlmConfig(apiKey = "test-key-123")

    // ---- Provider <-> transport contract --------------------------------

    @Test
    fun `image tool turn scopes function and image to the intended request`() = runBlocking {
        var request = ""
        val transport = object : StreamingLlmHttpTransport {
            override suspend fun postJson(
                url: String, apiKey: String, body: String, connectTimeoutMs: Long, requestTimeoutMs: Long,
            ): HttpTransportResponse = error("expected streaming")
            override fun postEvents(
                url: String, apiKey: String, body: String, connectTimeoutMs: Long, requestTimeoutMs: Long,
            ): Flow<LlmStreamFrame> {
                request = body
                return flowOf(
                    LlmStreamFrame.Data("""{"choices":[{"delta":{"content":"Please clarify"},"finish_reason":"stop"}]}"""),
                    LlmStreamFrame.Data("[DONE]"),
                )
            }
        }
        OpenAiLlmProvider(config, transport).streamImageToolCall(
            listOf(ChatMessage("system", "rules"), ChatMessage("user", "schedule it")),
            listOf(ToolDescriptor("calendar.create", "event", JsonObject(emptyMap()))),
            byteArrayOf(1, 2, 3),
        )
        val json = Json.parseToJsonElement(request).jsonObject
        val messages = json.getValue("messages").jsonArray
        assertEquals("rules", messages.first().jsonObject.getValue("content").jsonPrimitive.content)
        assertTrue(messages.last().toString().contains("data:image/jpeg;base64,AQID"))
        val fn = json.getValue("tools").jsonArray.single().jsonObject.getValue("function").jsonObject
        assertEquals("calendar.create", fn.getValue("name").jsonPrimitive.content)
    }

    @Test
    fun `distinct ids let OpenAI-compatible vendors coexist in one registry`() {
        val registry = LlmProviderRegistry()
        val openai = OpenAiLlmProvider(config, StubTransport(emptyList()), id = "openai")
        val deepseek = OpenAiLlmProvider(
            LlmConfig(apiKey = "dk", endpoint = "https://api.deepseek.com/v1/chat/completions"),
            StubTransport(emptyList()),
            id = "deepseek",
        )

        assertTrue(registry.register(openai))
        assertTrue(registry.register(deepseek))
        assertEquals(2, registry.size)
        assertEquals(listOf("openai", "deepseek"), registry.all().map { it.id })
    }

    @Test
    fun `chat maps transport 200 to Ok`() = runBlocking {
        val transport = StubTransport(
            responses = listOf(
                HttpTransportResponse(200, """{"choices":[{"message":{"role":"assistant","content":"hello"}}]}""")
            )
        )
        val provider = OpenAiLlmProvider(config, transport)

        val result = provider.chat(listOf(ChatMessage("user", "hi")))

        assertIs<LlmResponse.Ok>(result)
        assertEquals("hello", result.content)
    }

    @Test
    fun `image chat streams ordered JPEGs in the current user message and no tools`() = runBlocking {
        var request: String? = null
        val transport = object : StreamingLlmHttpTransport {
            override suspend fun postJson(
                url: String, apiKey: String, body: String, connectTimeoutMs: Long, requestTimeoutMs: Long,
            ): HttpTransportResponse = error("Expected the streaming transport")

            override fun postEvents(
                url: String, apiKey: String, body: String, connectTimeoutMs: Long, requestTimeoutMs: Long,
            ): Flow<LlmStreamFrame> {
                request = body
                return flowOf(
                    LlmStreamFrame.Data("""{"choices":[{"delta":{"content":"A red square"},"finish_reason":"stop"}]}"""),
                    LlmStreamFrame.Data("[DONE]"),
                )
            }
        }
        val deltas = mutableListOf<String>()
        val reply = OpenAiLlmProvider(config, transport).streamImageChat(
            "Compare these images.",
            listOf(byteArrayOf(1, 2, 3), byteArrayOf(4, 5, 6)),
            history = listOf(ChatMessage("user", "Earlier question"), ChatMessage("assistant", "Earlier answer")),
        ) { deltas += it }

        assertEquals(LlmResponse.Ok("A red square"), reply)
        assertEquals(listOf("A red square"), deltas)
        val body = Json.parseToJsonElement(checkNotNull(request)).jsonObject
        assertEquals("true", body.getValue("stream").jsonPrimitive.content)
        assertFalse(body.containsKey("tools"))
        val messages = body.getValue("messages").jsonArray
        assertEquals("Earlier question", messages[1].jsonObject.getValue("content").jsonPrimitive.content)
        assertEquals("Earlier answer", messages[2].jsonObject.getValue("content").jsonPrimitive.content)
        val user = messages.last().jsonObject
        assertEquals("user", user.getValue("role").jsonPrimitive.content)
        val parts = user.getValue("content").jsonArray.map { it.jsonObject }
        assertEquals("Compare these images.", parts[0].getValue("text").jsonPrimitive.content)
        assertEquals(listOf("text", "image_url", "image_url"), parts.map { it.getValue("type").jsonPrimitive.content })
        val urls = parts.drop(1).map { it.getValue("image_url").jsonObject.getValue("url").jsonPrimitive.content }
        assertEquals(listOf("data:image/jpeg;base64,AQID", "data:image/jpeg;base64,BAUG"), urls)
    }

    @Test
    fun `image chat keeps the single JPEG overload on a non-streaming transport`() = runBlocking {
        val response = HttpTransportResponse(200, """{"choices":[{"message":{"content":"A circle"}}]}""")
        val transport = StubTransport(listOf(response))
        val result = OpenAiLlmProvider(config, transport).streamImageChat("What is this?", byteArrayOf(1, 2, 3)) {
            error("The transport does not stream")
        }

        assertEquals(LlmResponse.Ok("A circle"), result)
        val body = Json.parseToJsonElement(checkNotNull(transport.lastBody)).jsonObject
        assertFalse(body.containsKey("stream"))
        assertFalse(body.containsKey("tools"))
        val parts = body.getValue("messages").jsonArray.last().jsonObject.getValue("content").jsonArray
        val image = parts[1].jsonObject.getValue("image_url").jsonObject.getValue("url").jsonPrimitive.content
        assertEquals("data:image/jpeg;base64,AQID", image)
    }

    @Test
    fun `chat maps non-200 to LLM_API_ERROR and 5xx is retryable`() = runBlocking {
        val transport = StubTransport(
            responses = listOf(
                HttpTransportResponse(429, """{"error":{"message":"rate limited"}}""")
            )
        )
        val provider = OpenAiLlmProvider(config, transport)

        val result = provider.chat(listOf(ChatMessage("user", "hi")))

        assertIs<LlmResponse.Err>(result)
        assertEquals("LLM_API_ERROR", result.code)
        assertFalse(result.retryable)
    }

    @Test
    fun `chat maps LlmTransportException to typed error`() = runBlocking {
        val transport = ThrowingTransport(LlmTransportException("LLM_TIMEOUT", "LLM request timed out", true))
        val provider = OpenAiLlmProvider(config, transport)

        val result = provider.chat(listOf(ChatMessage("user", "hi")))

        assertIs<LlmResponse.Err>(result)
        assertEquals("LLM_TIMEOUT", result.code)
        assertTrue(result.retryable)
    }

    @Test
    fun `chat maps ConnectException to LLM_CONNECT_ERROR`() = runBlocking {
        val transport = ThrowingTransport(ConnectException("connection refused"))
        val provider = OpenAiLlmProvider(config, transport)

        val result = provider.chat(listOf(ChatMessage("user", "hi")))

        assertIs<LlmResponse.Err>(result)
        assertEquals("LLM_CONNECT_ERROR", result.code)
        assertTrue(result.retryable)
    }

    @Test
    fun `chat maps IOException to LLM_NETWORK_ERROR`() = runBlocking {
        val transport = ThrowingTransport(IOException("socket reset"))
        val provider = OpenAiLlmProvider(config, transport)

        val result = provider.chat(listOf(ChatMessage("user", "hi")))

        assertIs<LlmResponse.Err>(result)
        assertEquals("LLM_NETWORK_ERROR", result.code)
    }

    @Test
    fun `empty tool schemas become typed objects without changing declared parameters`() = runBlocking {
        val response = HttpTransportResponse(200, """{"choices":[{"message":{"content":"ok"}}]}""")
        val transport = StubTransport(listOf(response))
        val declared = Json.parseToJsonElement(
            """{"type":"object","properties":{"id":{"type":"string"}},"required":["id"]}""",
        ).jsonObject
        OpenAiLlmProvider(config, transport).toolCall(
            messages = listOf(ChatMessage("user", "query")),
            tools = listOf(
                ToolDescriptor("latest", "Find latest", JsonObject(emptyMap())),
                ToolDescriptor("lookup", "Look up by ID", declared),
            ),
        )
        val body = Json.parseToJsonElement(checkNotNull(transport.lastBody)).jsonObject
        val parameters = body.getValue("tools").jsonArray.map {
            it.jsonObject.getValue("function").jsonObject.getValue("parameters")
        }
        assertEquals(Json.parseToJsonElement("""{"type":"object","properties":{}}"""), parameters.first())
        assertEquals(declared, parameters.last())
    }

    @Test
    fun `toolCall forwards transport errors`() = runBlocking {
        val transport = ThrowingTransport(LlmTransportException("LLM_TIMEOUT", "timed out", true))
        val provider = OpenAiLlmProvider(config, transport)

        val result = provider.toolCall(
            messages = listOf(ChatMessage("user", "hi")),
            tools = listOf(ToolDescriptor("cmd", "desc", JsonObject(emptyMap()))),
        )

        assertIs<ToolCallResponse.Err>(result)
        assertEquals("LLM_TIMEOUT", result.code)
    }

    // ---- Real HTTP round-trip through JdkLlmHttpTransport ---------------

    @Test
    fun `JdkLlmHttpTransport posts JSON with bearer auth`() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var receivedAuth: String? = null
        var receivedBody: String? = null
        server.createContext("/v1/chat/completions") { exchange ->
            receivedAuth = exchange.requestHeaders.getFirst("Authorization")
            receivedBody = exchange.requestBody.bufferedReader().readText()
            val payload = """{"choices":[{"message":{"role":"assistant","content":"ok"}}]}"""
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, payload.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(payload.toByteArray()) }
            exchange.close()
        }
        server.start()
        try {
            val transport = JdkLlmHttpTransport()
            val response = transport.postJson(
                url = "http://127.0.0.1:${server.address.port}/v1/chat/completions",
                apiKey = "test-key-123",
                body = """{"model":"gpt-4o-mini","messages":[]}""",
                connectTimeoutMs = 5_000,
                requestTimeoutMs = 5_000,
            )

            assertEquals(200, response.statusCode)
            assertEquals("Bearer test-key-123", receivedAuth)
            assertTrue(receivedBody.orEmpty().contains("gpt-4o-mini"))
            assertTrue(response.body.contains("choices"))
        } finally {
            server.stop(0)
        }
    }

    // ---- Test doubles ----------------------------------------------------

    private class StubTransport(
        private val responses: List<HttpTransportResponse>,
    ) : LlmHttpTransport {
        var lastBody: String? = null
            private set

        override suspend fun postJson(
            url: String,
            apiKey: String,
            body: String,
            connectTimeoutMs: Long,
            requestTimeoutMs: Long,
        ): HttpTransportResponse {
            lastBody = body
            return responses.first()
        }
    }

    private class ThrowingTransport(
        private val error: Throwable,
    ) : LlmHttpTransport {
        override suspend fun postJson(
            url: String,
            apiKey: String,
            body: String,
            connectTimeoutMs: Long,
            requestTimeoutMs: Long,
        ): HttpTransportResponse = throw error
    }
}
