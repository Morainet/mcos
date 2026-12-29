package com.morainet.mcos.android.demo.shell

/** Only the divergent suffix is stored. Nested versions travel with their parent question. */
internal data class MessageBranch(val messages: List<ChatMessage>, val outcome: String?) {
    val question: ChatMessage get() = messages.first()
}

internal val ChatMessage.rootId: Long get() = variantOf ?: id

internal fun SavedTask.versionIds(): Map<Long, List<Long>> {
    if (branches.isEmpty()) return emptyMap()
    val alternatives = branches.groupBy({ it.question.rootId }, { it.question.id })
    return buildMap {
        for (row in messages) {
            val siblings = alternatives[row.rootId] ?: continue
            if (row.role == ChatRole.USER) put(row.rootId, (siblings + row.id).sorted())
        }
    }
}

internal fun SavedTask.replaceFrom(index: Int, replacement: MessageBranch): SavedTask {
    val old = MessageBranch(messages.drop(index), outcome)
    require(old.question.role == ChatRole.USER && old.question.rootId == replacement.question.rootId)
    return copy(
        messages = messages.take(index) + replacement.messages,
        outcome = replacement.outcome,
        branches = branches.filterNot { it.question.id == replacement.question.id } + old,
    )
}

/** Do not replay previews, plan approvals, action results or a different document with the same name. */
internal fun ChatMessage.canResend(document: ChatDocument?): Boolean =
    role == ChatRole.USER && useAsContext && kind == ChatMessageKind.TEXT &&
        documentName == document?.name && (document == null || id >= document.historyFromId)

internal fun List<ChatMessage>.turnRequests(document: ChatDocument?): Map<Long, ChatMessage> {
    val requests = mutableMapOf<Long, ChatMessage>()
    var question: ChatMessage? = null
    for (row in this) {
        when {
            row.role == ChatRole.USER -> {
                question = row.takeIf { it.canResend(document) }
                question?.let { requests[it.id] = it }
            }
            row.kind == ChatMessageKind.PLAN || row.kind == ChatMessageKind.RESULT -> {
                question?.let { requests.remove(it.id) }
                question = null
            }
            row.role == ChatRole.AGENT && row.kind == ChatMessageKind.TEXT && row.useAsContext -> {
                question?.let {
                    // Older snapshots recorded web mode only on the answer.
                    val request = if (row.replyInfo?.search != null) it.copy(webRequest = true) else it
                    requests[request.id] = request
                    requests[row.id] = request
                }
                question = null
            }
        }
    }
    return requests
}

internal data class VersionPreview(val question: String, val answer: String?)

internal fun SavedTask.versionPreviews(questionId: Long): Map<Long, VersionPreview> {
    val index = messages.indexOfFirst { it.id == questionId && it.role == ChatRole.USER }
    if (index < 0) return emptyMap()
    val current = messages[index]
    fun preview(question: ChatMessage, tail: Sequence<ChatMessage>): VersionPreview {
        val answer = tail.takeWhile { it.role != ChatRole.USER }.firstOrNull {
            it.role == ChatRole.AGENT && it.kind == ChatMessageKind.TEXT && it.useAsContext
        }
        return VersionPreview(question.text.take(140), answer?.text?.take(200))
    }
    return buildMap {
        put(current.id, preview(current, messages.asSequence().drop(index + 1)))
        for (branch in branches) {
            if (branch.question.rootId == current.rootId) {
                put(branch.question.id, preview(branch.question, branch.messages.asSequence().drop(1)))
            }
        }
    }
}
