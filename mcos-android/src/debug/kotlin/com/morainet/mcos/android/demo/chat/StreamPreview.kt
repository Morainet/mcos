package com.morainet.mcos.android.demo.chat

import com.morainet.mcos.llm.HttpTransportResponse
import com.morainet.mcos.llm.LlmStreamFrame
import com.morainet.mcos.llm.StreamingLlmHttpTransport
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonPrimitive

internal val streamPreview: ((Boolean) -> StreamingLlmHttpTransport)? = ::LocalStreamPreview

/** Only the provider frames are simulated. The agent runs the built-in read and folds its real observation. */
private class LocalStreamPreview(private val chinese: Boolean) : StreamingLlmHttpTransport {
    private var queried = false

    override suspend fun postJson(
        url: String, apiKey: String, body: String, connectTimeoutMs: Long, requestTimeoutMs: Long,
    ): HttpTransportResponse = error("Preview requires streaming")

    override fun postEvents(
        url: String, apiKey: String, body: String, connectTimeoutMs: Long, requestTimeoutMs: Long,
    ): Flow<LlmStreamFrame> = flow {
        check(url == "local://preview" && apiKey.isEmpty())
        fun frame(delta: String, finish: String = "null") = LlmStreamFrame.Data(
            """{"choices":[{"delta":{$delta},"finish_reason":$finish}]}""",
        )
        suspend fun send(field: String, text: String, width: Int, interval: Long) {
            text.chunked(width).forEach {
                emit(frame(""""$field":${JsonPrimitive(it)}"""))
                delay(interval)
            }
        }
        if (!queried) {
            queried = true
            delay(500)
            val summary = if (chinese) "先查询最近完成的巡检，再核对记录编号。" else
                "Look up the most recent completed inspection and verify its ID."
            send("reasoning_summary", summary, if (chinese) 3 else 8, 155)
            val function = """"name":"record.latest_completed","arguments":"{""""
            emit(frame(""""tool_calls":[{"index":0,"id":"preview","function":{$function}}]"""))
            delay(1000)
            emit(frame(""""tool_calls":[{"index":0,"function":{"arguments":"}"}}]"""))
            emit(frame("", "\"tool_calls\""))
        } else {
            val found = body.contains("record.latest_completed → \\\"demo-002\\\"")
            val summary = when {
                !found -> if (chinese) "未能核对示例记录。" else "The sample could not be verified."
                chinese -> "查询返回了 demo-002。本次仅读取记录，没有导出文件。"
                else -> "The lookup returned demo-002. The read did not export a file."
            }
            send("reasoning_summary", summary, if (chinese) 3 else 8, 155)
            val answer = when {
                !found -> if (chinese) "查询未返回预期的示例记录。" else "The sample record was unavailable."
                chinese -> """
                    ### 最近完成的巡检
                    已找到记录 **demo-002**。本次查询只读取了记录编号。

                    | 项目 | 查询结果 |
                    | --- | --- |
                    | 巡检状态 | 已完成 |
                    | 文件导出 | 未执行 |

                    如需保存这份记录，请点输入框左侧的 **＋**，选择「导出最新巡检记录」，核对编号后再确认导出。
                """.trimIndent()
                else -> """
                    ### Latest completed inspection
                    Found **demo-002**. The lookup only returned the record ID.

                    | Item | Result |
                    | --- | --- |
                    | Inspection | Complete |
                    | Export | Not requested |

                    To save a file, tap **+**, choose **Export the latest completed inspection**, then verify the ID.
                """.trimIndent()
            }
            send("content", answer, if (chinese) 3 else 5, 115)
            emit(frame("", "\"stop\""))
        }
        emit(LlmStreamFrame.Data("[DONE]"))
    }
}
