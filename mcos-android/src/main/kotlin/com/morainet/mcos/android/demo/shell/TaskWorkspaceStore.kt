package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.records.InspectionTask
import com.morainet.mcos.sdk.SecureStore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

internal const val FIRST_TASK_ID = "main"
internal const val TASK_TITLE_LIMIT = 100
internal const val MAX_CHAT_IMAGES_PER_MESSAGE = 4

internal data class SavedTask(
    val id: String,
    val title: String = "",
    val draft: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val branches: List<MessageBranch> = emptyList(),
    val outcome: String? = null,
    val resumeAtMs: Long? = null,
    val unfinished: Boolean = false,
    val draftImageIds: List<String> = emptyList(),
    val document: ChatDocument? = null,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val updatedAtMs: Long? = null,
) {
    val visibleInHistory: Boolean
        get() = document != null || draft.isNotBlank() || draftImageIds.isNotEmpty() || messages.isNotEmpty() || resumeAtMs != null

    fun matches(query: String): Boolean = title.contains(query, ignoreCase = true) ||
        draft.contains(query, ignoreCase = true) ||
        outcome?.contains(query, ignoreCase = true) == true ||
        messages.any { message ->
            message.documentName?.contains(query, ignoreCase = true) == true ||
            message.text.contains(query, ignoreCase = true) ||
                message.toolCalls.any { it.commandId.contains(query, ignoreCase = true) }
        }
}

internal data class TaskWorkspace(
    val activeId: String = FIRST_TASK_ID,
    val tasks: List<SavedTask> = listOf(SavedTask(FIRST_TASK_ID)),
    val notes: List<String> = emptyList(),
    val useNotes: Boolean = true,
) {
    fun withTask(task: SavedTask): TaskWorkspace = copy(tasks = listOf(task) + tasks.filterNot { it.id == task.id })
}

/** One private, encrypted snapshot for task order, selection, drafts and the transcript. */
internal class TaskWorkspaceStore(private val secureStore: SecureStore) {
    suspend fun load(): TaskWorkspace? {
        val bytes = secureStore.get(KEY) ?: return null
        val root = Json.parseToJsonElement(bytes.decodeToString()).jsonObject
        require(root["version"]?.jsonPrimitive?.intOrNull == 1) { "Unsupported task history version" }
        val tasks = root.getValue("tasks").jsonArray.map { entry -> decodeTask(entry.jsonObject) }
        val activeId = root.getValue("activeId").jsonPrimitive.content
        require(tasks.map { it.id }.toSet().size == tasks.size && tasks.any { it.id == activeId }) {
            "Invalid task history"
        }
        val notes = (root["notes"] as? JsonArray).orEmpty().mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull?.takeIf { note -> note.isNotBlank() && note.length <= MAX_NOTE_LENGTH }
        }.distinct().take(MAX_NOTES)
        return TaskWorkspace(activeId, tasks, notes, root["useNotes"]?.jsonPrimitive?.booleanOrNull ?: true)
    }

    suspend fun save(workspace: TaskWorkspace) {
        val snapshot = buildJsonObject {
            put("version", 1)
            put("activeId", workspace.activeId)
            put("notes", buildJsonArray { workspace.notes.forEach { add(it) } })
            put("useNotes", workspace.useNotes)
            put("tasks", buildJsonArray { workspace.tasks.forEach { add(encodeTask(it)) } })
        }
        secureStore.put(KEY, snapshot.toString().encodeToByteArray())
    }

    private fun decodeTask(entry: JsonObject): SavedTask {
        val outcome = entry["outcome"]?.jsonPrimitive?.contentOrNull
        val unfinished = entry["unfinished"]?.jsonPrimitive?.booleanOrNull == true
        val messages = entry.getValue("messages").jsonArray
        return SavedTask(
            id = entry.getValue("id").jsonPrimitive.content,
            document = (entry["document"] as? JsonObject)?.let {
                ChatDocument(it.getValue("name").jsonPrimitive.content, it.getValue("text").jsonPrimitive.content,
                    it["truncated"]?.jsonPrimitive?.booleanOrNull == true, it["historyFromId"]?.jsonPrimitive?.longOrNull ?: 0)
            },
            pinned = entry["pinned"]?.jsonPrimitive?.booleanOrNull ?: false,
            archived = entry["archived"]?.jsonPrimitive?.booleanOrNull ?: false,
            updatedAtMs = entry["updatedAtMs"]?.jsonPrimitive?.longOrNull,
            title = entry["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            draft = entry["draft"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            messages = decodeMessages(messages, outcome, unfinished),
            branches = (entry["branches"] as? JsonArray).orEmpty().mapNotNull { value ->
                val branch = value.jsonObject
                val result = branch["outcome"]?.jsonPrimitive?.contentOrNull
                val tail = decodeMessages(branch.getValue("messages").jsonArray, result, false)
                if (tail.firstOrNull()?.role == ChatRole.USER) MessageBranch(tail, result) else null
            },
            outcome = outcome,
            resumeAtMs = entry["resumeAtMs"]?.jsonPrimitive?.longOrNull,
            unfinished = unfinished,
            draftImageIds = entry.imageIds(key = "draftImageIds", legacyKey = "draftImageId"),
        )
    }

    private fun decodeMessages(messages: JsonArray, outcome: String?, unfinished: Boolean): List<ChatMessage> =
        messages.mapIndexedNotNull { index, value ->
            val message = value.jsonObject
            val role = ChatRole.valueOf(message.getValue("role").jsonPrimitive.content)
            val text = message.getValue("text").jsonPrimitive.content
            // Older transcripts identify the final answer by its exact terminal outcome.
            val legacyDialogue = when (role) {
                ChatRole.USER -> text != InspectionTask.TITLE
                ChatRole.AGENT -> !unfinished && index == messages.lastIndex && text == outcome
                ChatRole.SYSTEM -> false
            }
            val useAsContext = message["useAsContext"]?.jsonPrimitive?.booleanOrNull ?: legacyDialogue
            val storedKind = message["kind"]?.jsonPrimitive?.contentOrNull
            // A check mark alone is not evidence that an action succeeded.
            val kind = when {
                role != ChatRole.AGENT || useAsContext -> ChatMessageKind.TEXT
                storedKind != null -> ChatMessageKind.entries.find { it.name == storedKind } ?: ChatMessageKind.TEXT
                !unfinished && index == messages.lastIndex && outcome != null && text == "✓ $outcome" ->
                    ChatMessageKind.RESULT
                else -> ChatMessageKind.TEXT
            }
            val calls = if (kind == ChatMessageKind.TOOLS) message.toolCalls(text) else emptyList()
            if (kind == ChatMessageKind.TOOLS && calls.isEmpty()) return@mapIndexedNotNull null
            ChatMessage(
                id = requireNotNull(message.getValue("id").jsonPrimitive.longOrNull),
                role = role,
                text = text,
                variantOf = message["variantOf"]?.jsonPrimitive?.longOrNull,
                webRequest = message["webRequest"]?.jsonPrimitive?.booleanOrNull ?: false,
                documentName = message["documentName"]?.jsonPrimitive?.contentOrNull,
                useAsContext = useAsContext,
                kind = kind,
                toolCalls = calls,
                replyInfo = if (kind == ChatMessageKind.TEXT && role == ChatRole.AGENT) {
                    (message["reply"] as? JsonObject)?.decodeReply()
                } else null,
                retryOfUserMessageId = message["retryOfUserMessageId"]?.jsonPrimitive?.longOrNull,
                imageIds = message.imageIds(key = "imageIds", legacyKey = "imageId"),
            )
        }

    private fun JsonObject.decodeReply(): ReplyInfo? {
        val total = (this["durationMs"] as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 } ?: return null
        return ReplyInfo(
            summary = (this["summary"] as? JsonPrimitive)?.contentOrNull.orEmpty().take(MAX_REPLY_SUMMARY),
            observations = (this["observations"] as? JsonPrimitive)?.intOrNull?.coerceAtLeast(0) ?: 0,
            firstTextMs = (this["firstTextMs"] as? JsonPrimitive)?.longOrNull?.takeIf { it in 0..total },
            totalMs = total,
            search = (this["search"] as? JsonObject)?.restoreSearch(),
            preview = (this["preview"] as? JsonPrimitive)?.booleanOrNull == true,
        )
    }

    private fun JsonObject.toolCalls(text: String): List<ToolCall> =
        (this["toolCalls"] as? JsonArray).orEmpty().mapNotNull { value ->
            val entry = value as? JsonObject ?: return@mapNotNull null
            val id = (entry["commandId"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val name = (entry["status"] as? JsonPrimitive)?.contentOrNull
            val status = ToolStatus.entries.find { it.name == name && !it.active } ?: ToolStatus.INTERRUPTED
            val duration = (entry["durationMs"] as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0 }
            val reading = if (status == ToolStatus.SUCCEEDED) {
                entry["reading"]?.let { toolReading(id, it) } ?: legacyReading(id, text)
            } else null
            ToolCall(id, status, duration, reading = reading)
        }

    private fun JsonObject.imageIds(key: String, legacyKey: String): List<String> {
        val ids = (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: listOfNotNull((this[legacyKey] as? JsonPrimitive)?.contentOrNull)
        return ids.filter(String::isNotBlank).distinct().take(MAX_CHAT_IMAGES_PER_MESSAGE)
    }

    private fun encodeTask(task: SavedTask): JsonObject = buildJsonObject {
        put("id", task.id)
        put("title", task.title)
        put("pinned", task.pinned)
        put("archived", task.archived)
        task.updatedAtMs?.let { put("updatedAtMs", it) }
        put("draft", task.draft)
        task.document?.let { doc ->
            put("document", buildJsonObject {
                put("name", doc.name)
                put("text", doc.text)
                put("truncated", doc.truncated)
                put("historyFromId", doc.historyFromId)
            })
        }
        if (task.draftImageIds.isNotEmpty()) {
            put("draftImageIds", buildJsonArray { task.draftImageIds.forEach { add(it) } })
        }
        task.outcome?.let { put("outcome", it) }
        task.resumeAtMs?.let { put("resumeAtMs", it) }
        put("unfinished", task.unfinished)
        put("messages", encodeMessages(task.messages))
        if (task.branches.isNotEmpty()) put("branches", buildJsonArray {
            task.branches.forEach { branch ->
                add(buildJsonObject {
                    branch.outcome?.let { put("outcome", it) }
                    put("messages", encodeMessages(branch.messages))
                })
            }
        })
    }

    private fun encodeMessages(messages: List<ChatMessage>): JsonArray = buildJsonArray {
        messages.forEach { message ->
            add(buildJsonObject {
                put("id", message.id)
                put("role", message.role.name)
                message.variantOf?.let { put("variantOf", it) }
                if (message.webRequest) put("webRequest", true)
                put("kind", message.kind.name)
                put("text", message.text)
                message.documentName?.let { put("documentName", it) }
                put("useAsContext", message.useAsContext)
                message.retryOfUserMessageId?.let { put("retryOfUserMessageId", it) }
                message.replyInfo?.let { info ->
                    put("reply", buildJsonObject {
                        info.totalMs?.let { put("durationMs", it) }
                        info.firstTextMs?.let { put("firstTextMs", it) }
                        if (info.summary.isNotBlank()) put("summary", info.summary)
                        if (info.observations > 0) put("observations", info.observations)
                        info.search?.let { put("search", it.json()) }
                        if (info.preview) put("preview", true)
                    })
                }
                if (message.toolCalls.isNotEmpty()) {
                    put("toolCalls", buildJsonArray {
                        message.toolCalls.forEach { call ->
                            add(buildJsonObject {
                                put("commandId", call.commandId)
                                put("status", call.status.name)
                                call.reading?.let { put("reading", it) }
                                call.durationMs?.let { put("durationMs", it) }
                            })
                        }
                    })
                }
                if (message.imageIds.isNotEmpty()) {
                    put("imageIds", buildJsonArray { message.imageIds.forEach { add(it) } })
                }
            })
        }
    }

    private companion object {
        const val KEY = "agent_task_workspace"
    }
}
