package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.llm.ModelStreamActivity

/** Presentation metadata, kept separate from text copied into the next model request. */
data class ReplyInfo(
    val summary: String = "",
    val observations: Int = 0,
    val firstTextMs: Long? = null,
    val totalMs: Long? = null,
    val preview: Boolean = false,
    val search: SearchTrace? = null,
)

/** Lives only for one request. Its ID anchors the disclosure across the first token and final answer. */
data class ReplyActivity(
    val id: Long,
    val info: ReplyInfo = ReplyInfo(),
    val preparingTools: Int = 0,
    val reading: Boolean = false,
    private val startedAt: Long = System.nanoTime(),
) {
    fun elapsedMs(): Long = ((System.nanoTime() - startedAt) / 1_000_000).coerceAtLeast(0)

    fun receive(event: ModelStreamActivity): ReplyActivity = when (event) {
        is ModelStreamActivity.PreparingTools -> copy(preparingTools = event.count)
        is ModelStreamActivity.SummaryDelta -> copy(
            info = info.copy(summary = (info.summary + event.text).take(MAX_REPLY_SUMMARY)),
        )
    }

    fun observed(): ReplyActivity = copy(
        preparingTools = 0, reading = false,
        info = info.copy(
            firstTextMs = null,
            observations = info.observations + 1,
            summary = if (info.summary.isBlank()) "" else info.summary.trimEnd() + "\n",
        ),
    )

    fun startedText(): ReplyActivity = if (info.firstTextMs != null) this else copy(
        info = info.copy(firstTextMs = elapsedMs()),
        preparingTools = 0,
    )
}

internal const val MAX_REPLY_SUMMARY = 2048
