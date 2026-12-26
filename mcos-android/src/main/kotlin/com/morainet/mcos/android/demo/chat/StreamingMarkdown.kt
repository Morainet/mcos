package com.morainet.mcos.android.demo.chat

/** A temporary parse input for the live preview. Stored text and the final response are untouched. */
internal fun streamingMarkdown(text: String): String {
    val startOfLine = text.lastIndexOf('\n') + 1
    val line = text.substring(startOfLine)
    if (text.contains("```") || text.contains("~~~")) {
        var fence: Char? = null
        text.lineSequence().forEach {
            val trimmed = it.trimStart()
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                if (fence == null) fence = trimmed.first()
                else if (fence == trimmed.first() && trimmed.trimEnd().all { c -> c == fence }) fence = null
            }
        }
        if (fence != null) return text
    }
    // Preview a complete header while the delimiter row is arriving. Never synthesize cell
    // values or change persisted text. Ambiguous escaped pipes wait for the actual separator.
    if (line.startsWith('|') || line.isEmpty()) {
        val previousStart = text.lastIndexOf('\n', startIndex = startOfLine - 2) + 1
        val previous = text.substring(previousStart, (startOfLine - 1).coerceAtLeast(0))
        if (line.startsWith('|') && previous.isBlank()) return text.take(startOfLine)
        if (previous.startsWith('|') && previous.count { it == '|' } >= 2 &&
            line.all { it in "| -:\t" } && previous.any { it !in "| -:\t" }
        ) {
            val before = text.lastIndexOf('\n', startIndex = previousStart - 2) + 1
            if (previousStart == 0 || text.substring(before, previousStart).isBlank()) {
                val header = previous.trimEnd()
                val columns = header.count { it == '|' } - 1
                if (header.endsWith('|') && columns in 1..32 && '\\' !in header && '`' !in header) {
                    return text.take(startOfLine) + "|" + "---|".repeat(columns)
                }
                return text.take(previousStart)
            }
        }
        if (line.trimEnd() == "|") return text.take(startOfLine)
    }
    if ("**" !in line || '`' in line || '\\' in line) return text
    var open = false
    var start = 0
    while (true) {
        val marker = line.indexOf("**", start)
        if (marker < 0) break
        open = !open
        start = marker + 2
    }
    return when {
        !open -> text
        start == line.length -> text.dropLast(2)
        line[start].isWhitespace() -> text
        line.endsWith('*') -> text + "*"
        else -> text.trimEnd() + "**"
    }
}
