package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.shell.TASK_TITLE_LIMIT
import com.morainet.mcos.android.demo.shell.TaskHistoryEntry
import com.morainet.mcos.android.demo.shell.TaskHistoryStatus
import com.morainet.mcos.android.demo.ui.McosToolbar
import com.morainet.mcos.android.demo.ui.McosToolbarBack
import com.morainet.mcos.android.demo.ui.McosToolbarButton
import com.morainet.mcos.android.demo.ui.SettingsDivider

@Composable
internal fun TaskLibraryPage(
    ui: McosUiState,
    canSwitch: Boolean,
    onBack: () -> Unit,
    openForSearch: Boolean,
    backToDrawer: Boolean,
    canFocusSearch: Boolean,
    onSearch: (String) -> Unit,
    onManage: (String) -> Unit,
    onNewTask: () -> Unit,
    onOpenTask: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    var archived by rememberSaveable { mutableStateOf(false) }
    val history = ui.taskSearchMatches ?: ui.taskHistory
    val hasArchive = ui.taskHistory.any { it.archived }
    val showArchive = !openForSearch && archived && hasArchive
    val entries = remember(history, showArchive, openForSearch) {
        history.filter { openForSearch || it.archived == showArchive }.sortedByDescending { it.pinned }
    }
    val palette = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val searchFocus = remember { FocusRequester() }
    var pendingSearchFocus by rememberSaveable(openForSearch) { mutableStateOf(openForSearch) }
    LaunchedEffect(windowFocused, canFocusSearch, pendingSearchFocus) {
        if (windowFocused && canFocusSearch && pendingSearchFocus) {
            withFrameNanos { }
            searchFocus.requestFocus()
            withFrameNanos { }
            keyboard?.show()
            pendingSearchFocus = false
        }
    }

    val searchLabel = stringResource(R.string.workspace_search)
    val searchField: @Composable (Modifier) -> Unit = { modifier ->
        BasicTextField(
            value = ui.taskSearchQuery,
            onValueChange = onSearch,
            modifier = modifier.focusRequester(searchFocus)
                .semantics { contentDescription = searchLabel },
            cursorBrush = SolidColor(palette.primary),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            decorationBox = { innerField ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = palette.surface,
                ) {
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(start = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = palette.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(
                            Modifier.weight(1f)
                                .padding(
                                    top = 10.dp,
                                    bottom = 10.dp,
                                    end = if (ui.taskSearchQuery.isEmpty()) 14.dp else 0.dp,
                                ),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (ui.taskSearchQuery.isEmpty()) {
                                Text(
                                    searchLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerField()
                        }
                        if (ui.taskSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearch("") },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    stringResource(R.string.workspace_clear_search),
                                    tint = palette.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            },
        )
    }
    Column(Modifier.fillMaxSize()) {
        val backLabel = stringResource(if (backToDrawer) R.string.workspace_back_to_drawer else R.string.workspace_back)
        val backButton: @Composable () -> Unit = {
            McosToolbarBack(
                label = backLabel,
                onClick = {
                    focus.clearFocus()
                    onBack()
                },
            )
        }
        if (openForSearch) {
            McosToolbar(navigation = backButton, actions = {}, field = { searchField(Modifier.fillMaxWidth()) })
        } else {
            McosToolbar(
                title = stringResource(R.string.workspace_all_conversations),
                navigation = backButton,
                actions = {
                    McosToolbarButton(
                        Icons.Default.Add,
                        stringResource(R.string.workspace_new_chat),
                        onClick = {
                            focus.clearFocus()
                            onNewTask()
                        },
                        enabled = canSwitch,
                    )
                },
            )
            searchField(Modifier.fillMaxWidth().padding(bottom = 12.dp))
        }
        if (!openForSearch && hasArchive) {
            FilterChip(
                selected = showArchive,
                onClick = { archived = !showArchive },
                label = { Text(stringResource(R.string.workspace_archived)) },
                leadingIcon = { Icon(Icons.Outlined.Archive, null, Modifier.size(17.dp)) },
            )
        }
        if (!canSwitch && ui.tasksReady) {
            Text(stringResource(R.string.workspace_busy), style = MaterialTheme.typography.bodySmall)
        }
        val emptyMessage = when {
            !ui.tasksReady -> stringResource(R.string.workspace_loading)
            entries.isNotEmpty() -> null
            ui.taskSearchMatches != null -> stringResource(R.string.workspace_no_matches)
            else -> stringResource(R.string.workspace_empty)
        }
        if (emptyMessage != null) {
            Text(emptyMessage, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = if (openForSearch) 12.dp else 0.dp, bottom = 16.dp),
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                val top = if (index == 0) McosRadius.lg else 0.dp
                val bottom = if (index == entries.lastIndex) McosRadius.lg else 0.dp
                val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
                TaskHistoryRow(
                    entry = entry,
                    current = entry.id == ui.activeTaskId,
                    enabled = canSwitch,
                    shape = shape,
                    showDivider = index < entries.lastIndex,
                    onOpen = {
                        focus.clearFocus()
                        onOpenTask(entry.id)
                    },
                    onManage = {
                        focus.clearFocus()
                        onManage(entry.id)
                    },
                )
            }
        }
    }

}

@Composable
private fun TaskHistoryRow(
    entry: TaskHistoryEntry,
    current: Boolean,
    enabled: Boolean,
    shape: Shape,
    showDivider: Boolean,
    onOpen: () -> Unit,
    onManage: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = shape,
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f)
                        .semantics { selected = current }
                        .combinedClickable(
                            enabled = enabled, onClick = onOpen, onLongClick = onManage,
                            onLongClickLabel = stringResource(R.string.workspace_manage),
                        )
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(36.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        val (icon, description) = when {
                            entry.archived -> Icons.Outlined.Archive to stringResource(R.string.workspace_archived)
                            entry.pinned -> Icons.Outlined.PushPin to stringResource(R.string.workspace_pinned)
                            else -> Icons.Outlined.ChatBubbleOutline to null
                        }
                        Icon(icon, contentDescription = description, modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val subtitle = when (entry.status) {
                            TaskHistoryStatus.WAITING -> stringResource(R.string.chat_waiting)
                            TaskHistoryStatus.RUNNING -> stringResource(R.string.chat_running)
                            TaskHistoryStatus.DRAFT -> stringResource(R.string.chat_draft)
                            null -> entry.subtitle
                        }
                        if (subtitle.isNotBlank()) Text(
                            subtitle, style = MaterialTheme.typography.bodySmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onManage, enabled = enabled) {
                    Icon(Icons.Default.MoreHoriz, stringResource(R.string.workspace_manage), Modifier.size(20.dp))
                }
            }
            if (showDivider) SettingsDivider(inset = 62.dp)
        }
    }
}

@Composable
internal fun RenameTaskDialog(entry: TaskHistoryEntry, enabled: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var title by rememberSaveable(entry.id) { mutableStateOf(entry.title) }
    val canSave = enabled && title.isNotBlank() && title.trim() != entry.title
    val save: () -> Unit = { if (canSave) onSave(title) }
    AgentDialog(
        title = stringResource(R.string.workspace_rename),
        dismiss = onDismiss,
        actions = { DialogActions(stringResource(R.string.workspace_save), onDismiss, save, enabled = canSave) },
    ) {
        DialogField(title, { if (it.length <= TASK_TITLE_LIMIT) title = it },
            stringResource(R.string.workspace_title), TASK_TITLE_LIMIT, onDone = save)
    }
}
