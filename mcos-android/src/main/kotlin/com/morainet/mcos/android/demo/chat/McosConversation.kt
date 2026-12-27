package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.ChatMessage
import com.morainet.mcos.android.demo.shell.ChatMessageKind
import com.morainet.mcos.android.demo.shell.ChatRole
import com.morainet.mcos.android.demo.shell.ReplyActivity
import com.morainet.mcos.android.demo.shell.ReplyInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Fold adjacent trace and answer into the same keyed row without altering the saved transcript. */
internal fun conversationRows(messages: List<ChatMessage>, liveId: Long?): List<ChatMessage> = buildList {
    for (message in messages) {
        val trace = lastOrNull()
        if (trace?.kind == ChatMessageKind.TOOLS && message.role == ChatRole.AGENT &&
            message.kind == ChatMessageKind.TEXT && (message.replyInfo != null || message.id == liveId)
        ) {
            removeAt(lastIndex)
            add(message.copy(toolCalls = trace.toolCalls))
        } else add(message)
    }
}

@Composable
internal fun TaskConversation(
    messages: List<ChatMessage>,
    activity: ReplyActivity?,
    slow: Boolean,
    canRestoreRequest: Boolean,
    onRestoreRequest: (Long) -> Unit,
    imageStore: ChatImageStore,
    onOpenImages: (List<String>, Int) -> Unit,
    modifier: Modifier,
) {
    val rows = remember(messages, activity?.id) { conversationRows(messages, activity?.id) }
    val latest = rows.last()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // The user row and live reply can arrive in the same frame.
    val requestId = rows.lastOrNull { it.role == ChatRole.USER }?.id
    LaunchedEffect(requestId) {
        if (latest.role == ChatRole.USER || activity != null) list.scrollToItem(0)
    }
    // Reverse layout follows new lines at the bottom. Inside a long response, preserve
    // the distance from its top instead, without interrupting a drag or fling.
    LaunchedEffect(list, latest.id) {
        if (activity?.id != latest.id) return@LaunchedEffect
        var previousHeight: Int? = null
        snapshotFlow {
            if (list.firstVisibleItemIndex == 1 && list.canScrollBackward) {
                list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == latest.id }?.size
            } else null
        }.collect { height ->
            val before = previousHeight
            previousHeight = height
            if (height != null && before != null && height != before) {
                list.dispatchRawDelta((height - before).toFloat())
            }
        }
    }
    val showLatest by remember(list) {
        derivedStateOf { list.canScrollBackward }
    }

    Box(modifier) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = McosSpace.xl, bottom = McosSpace.lg),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(McosSpace.xxl, Alignment.Top),
        ) {
            // Index zero anchors the bottom even while the last message grows.
            item(key = "conversation-footer") {
                Spacer(Modifier.height(1.dp))
            }
            itemsIndexed(rows.asReversed(), key = { _, message -> message.id }) { index, message ->
                if (message.kind == ChatMessageKind.TOOLS) {
                    ReplyHeader(message.id, ReplyInfo(), null, false, message.toolCalls)
                } else if (message.role == ChatRole.AGENT && message.kind != ChatMessageKind.TEXT) {
                    TaskCard(message)
                } else {
                    val previous = rows.getOrNull(rows.lastIndex - index - 1)
                    val editRetry: (() -> Unit)? =
                        if (index == 0 && canRestoreRequest && message.retryOfUserMessageId != null) {
                            { onRestoreRequest(message.id) }
                        } else null
                    TaskMessage(
                        message, previous?.role != ChatRole.AGENT || previous.kind != ChatMessageKind.TEXT,
                        editRetry, imageStore, onOpenImages,
                        activity?.takeIf { it.id == message.id }, slow,
                    )
                }
            }
        }
        if (showLatest) {
            FilledTonalIconButton(
                onClick = { scope.launch { list.animateScrollToItem(0) } },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = McosSpace.md),
            ) {
                Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.chat_latest))
            }
        }
    }
}

@Composable
internal fun TaskProgress(message: String, spinning: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().padding(McosSpace.lg).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
    ) {
        if (spinning) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
        Text(
            message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun TaskMessage(
    message: ChatMessage,
    showAgentLabel: Boolean,
    onEditRetry: (() -> Unit)?,
    imageStore: ChatImageStore,
    onOpenImages: (List<String>, Int) -> Unit,
    live: ReplyActivity?,
    slow: Boolean,
) {
    when (message.role) {
        ChatRole.USER -> Box(
            Modifier.fillMaxWidth().padding(start = 40.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = McosRadius.xl,
                    topEnd = McosRadius.xl,
                    bottomStart = McosRadius.xl,
                    bottomEnd = McosRadius.sm,
                ),
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    message.documentName?.let {
                        Text(it, Modifier.padding(horizontal = McosSpace.xl, vertical = McosSpace.sm),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    if (message.imageIds.isNotEmpty()) {
                        Row(
                            modifier = Modifier.padding(McosSpace.md).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(McosSpace.sm),
                        ) {
                            val size = if (message.imageIds.size == 1) Modifier.size(188.dp, 144.dp)
                            else Modifier.size(136.dp, 108.dp)
                            message.imageIds.forEachIndexed { index, id ->
                                key(id) {
                                    ChatImagePreview(
                                        id, imageStore, size,
                                        label = stringResource(R.string.chat_attached, index + 1),
                                        onOpen = { onOpenImages(message.imageIds, index) },
                                    )
                                }
                            }
                        }
                    }
                    SelectionContainer {
                        Text(
                            message.text,
                            modifier = Modifier.padding(horizontal = McosSpace.xl, vertical = McosSpace.lg),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
        ChatRole.AGENT -> Column(
            Modifier.fillMaxWidth().padding(horizontal = McosSpace.xs),
            verticalArrangement = Arrangement.spacedBy(McosSpace.xs),
        ) {
            val info = live?.info ?: message.replyInfo
            if (info != null) {
                ReplyHeader(message.id, info, live, slow, message.toolCalls)
            } else if (showAgentLabel) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(McosSpace.sm),
                ) {
                    HaloMark(Modifier.size(24.dp))
                    Text(
                        stringResource(R.string.chat_brand_name),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            val complete = message.useAsContext || message.replyInfo != null
            if (info?.search != null && info.search.sources.isNotEmpty()) {
                WebAnswer(message.text, info.search)
            } else if (message.text.isNotBlank()) {
                SelectionContainer {
                    MarkdownReply(message.text, canCopyCode = complete, streaming = live != null)
                }
            }
            if (complete && message.text.isNotBlank()) {
                CopyToClipboardButton(message.text, label = stringResource(R.string.chat_copy_reply))
            }
        }
        ChatRole.SYSTEM -> Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(McosRadius.md),
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Row(
                modifier = Modifier.padding(McosSpace.lg),
                horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
            ) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                Column {
                    SelectionContainer {
                        Text(message.text, style = MaterialTheme.typography.bodySmall)
                    }
                    if (onEditRetry != null) {
                        TextButton(onClick = onEditRetry) { Text(stringResource(R.string.chat_retry)) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CopyToClipboardButton(text: String, label: String) {
    val clipboard = LocalClipboardManager.current
    val copiedLabel = stringResource(R.string.task_copied)
    var copied by remember(text) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1_500L)
            copied = false
        }
    }

    IconButton(
        onClick = {
            clipboard.setText(AnnotatedString(text))
            copied = true
        },
        modifier = Modifier.semantics {
            if (copied) stateDescription = copiedLabel
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Icon(
            imageVector = if (copied) Icons.Default.Check else Icons.Outlined.ContentCopy,
            contentDescription = label,
            tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun TaskCard(message: ChatMessage) {
    val palette = MaterialTheme.colorScheme
    val plan = message.kind == ChatMessageKind.PLAN
    val content = if (plan) message.text else message.text.removePrefix("✓ ")
    val title = if (plan) stringResource(R.string.task_plan) else content.substringBefore('\n')
    val details = if (plan) content else content.substringAfter('\n', "")
    var expanded by rememberSaveable(message.id) { mutableStateOf(false) }
    val toggle = if (details.isNotBlank()) {
        Modifier.clickable(
            role = Role.Button,
            onClickLabel = stringResource(if (expanded) R.string.chat_result_collapse else R.string.chat_result_expand),
            onClick = { expanded = !expanded },
        )
    } else {
        Modifier
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McosRadius.lg),
        color = palette.surface,
        contentColor = palette.onSurface,
        border = BorderStroke(1.dp, palette.outlineVariant),
    ) {
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).then(toggle)
                        .heightIn(min = 52.dp).padding(horizontal = McosSpace.lg, vertical = McosSpace.md),
                    horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (plan) Icons.AutoMirrored.Outlined.FactCheck else Icons.Default.CheckCircle,
                        contentDescription = if (plan) null else stringResource(R.string.task_completed),
                        tint = if (plan) palette.primary else palette.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (details.isNotBlank()) {
                        Icon(
                            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (!plan) CopyToClipboardButton(content, stringResource(R.string.task_copy_result))
            }
            if (expanded) {
                Surface(
                    color = palette.surfaceVariant,
                    shape = RoundedCornerShape(McosRadius.md),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = McosSpace.md).padding(bottom = McosSpace.md),
                ) {
                    SelectionContainer {
                        Text(
                            details,
                            modifier = Modifier.padding(McosSpace.lg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurface,
                        )
                    }
                }
            }
        }
    }
}
