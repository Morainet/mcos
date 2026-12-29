package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.LocalMcosDarkTheme
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.HistorySection
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.shell.groupHistory
import com.morainet.mcos.android.demo.ui.McosToolbar
import com.morainet.mcos.android.demo.ui.McosToolbarButton
import com.morainet.mcos.android.demo.ui.SettingsDivider

@Composable
internal fun WorkspaceDrawer(
    ui: McosUiState,
    motion: DrawerMotion,
    listState: LazyListState,
    canSwitch: Boolean,
    onDismiss: () -> Unit,
    onNewTask: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onChangeDarkTheme: (Boolean) -> Unit,
    onManage: (String) -> Unit,
) {
    val dark = LocalMcosDarkTheme.current
    val groups = remember(ui.taskHistory) { groupHistory(ui.taskHistory) }
    val first = groups.keys.firstOrNull()
    val palette = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val drawerWidth = minOf(maxWidth * DrawerWidthFraction, DrawerMaxWidth)
        val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = .32f * motion.progress) }
                .clearAndSetSemantics { }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = stringResource(R.string.workspace_close),
                    onClick = onDismiss,
                ),
        )
        Surface(
            modifier = Modifier.width(drawerWidth).fillMaxHeight()
                .graphicsLayer {
                    translationX = direction * (motion.progress - 1f) * size.width
                },
            shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp),
            color = palette.background,
        ) {
            Box(Modifier.safeDrawingPadding()) {
                Column(Modifier.fillMaxSize().padding(horizontal = McosSpace.xl, vertical = McosSpace.md)) {
                    McosToolbar(
                        field = {
                            Text(
                                stringResource(R.string.chat_brand_name),
                                Modifier.fillMaxWidth().padding(start = McosSpace.xs),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        navigation = { HaloMark(Modifier.padding(start = 8.dp).size(30.dp)) },
                        actions = {
                            McosToolbarButton(
                                Icons.Default.Close, stringResource(R.string.workspace_close), onDismiss,
                            )
                        },
                    )
                    val shortcuts: @Composable () -> Unit = {
                        DrawerAction(
                            stringResource(R.string.workspace_search), Icons.Default.Search,
                            palette.surfaceVariant, palette.onSurfaceVariant, onOpenSearch,
                        )
                        DrawerAction(
                            stringResource(R.string.workspace_new_chat), NewChatIcon,
                            palette.background, palette.onSurface, onNewTask, canSwitch,
                        )
                    }
                    // Keep history reachable in landscape and split screen.
                    val pinShortcuts = this@BoxWithConstraints.maxHeight >= 540.dp
                    if (pinShortcuts) shortcuts()
                    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                        item {
                            if (!pinShortcuts) shortcuts()
                            DrawerAction(
                                stringResource(R.string.workspace_capabilities), Icons.Outlined.Widgets,
                                palette.background, palette.onSurface, onOpenCapabilities,
                            )
                            SettingsDivider(inset = 0.dp)
                            Row(
                                Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(first?.title ?: R.string.workspace_recent),
                                    Modifier.weight(1f).semantics { heading() },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onSurfaceVariant,
                                )
                                TextButton(onClick = onOpenHistory) {
                                    Text(stringResource(R.string.workspace_history))
                                }
                            }
                        }
                        if (groups.isEmpty()) {
                            item {
                                Text(
                                    stringResource(
                                        if (ui.tasksReady) R.string.workspace_empty
                                        else R.string.workspace_loading,
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceVariant,
                                )
                            }
                        }
                        groups.forEach { (group, tasks) ->
                            if (group != first) {
                                item {
                                    Text(
                                        stringResource(group.title),
                                        Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp)
                                            .semantics { heading() },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.onSurfaceVariant,
                                    )
                                }
                            }
                            items(tasks, key = { it.id }) { task ->
                                val current = task.id == ui.activeTaskId
                                Text(
                                    task.title,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(McosRadius.sm))
                                        .background(if (current) palette.primaryContainer else Color.Transparent)
                                        .semantics { selected = current }
                                        .combinedClickable(
                                            enabled = canSwitch,
                                            onClick = { onOpenTask(task.id) },
                                            onLongClickLabel = stringResource(R.string.workspace_manage),
                                            onLongClick = { onManage(task.id) },
                                        )
                                        .padding(horizontal = 8.dp, vertical = 14.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (canSwitch) palette.onSurface else palette.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    SettingsDivider(inset = 0.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(McosRadius.md))
                                .clickable(onClick = onOpenModels).padding(McosSpace.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(McosSpace.lg),
                        ) {
                            Box(
                                Modifier.size(38.dp).background(palette.surfaceVariant, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Tune, null, Modifier.size(20.dp))
                            }
                            Column {
                                Text(
                                    stringResource(R.string.model_settings_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    ui.selectedVendor.takeIf { it.usable }?.model
                                        ?: stringResource(R.string.model_settings_unconfigured),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        McosToolbarButton(
                            if (dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            stringResource(if (dark) R.string.workspace_light_mode else R.string.workspace_dark_mode),
                            { onChangeDarkTheme(!dark) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerAction(
    text: String,
    icon: ImageVector,
    background: Color,
    color: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        shape = RoundedCornerShape(McosRadius.lg),
        color = background,
        contentColor = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(McosSpace.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)

        }
    }
}

private val HistorySection.title: Int
    get() = when (this) {
        HistorySection.PINNED -> R.string.workspace_pinned
        HistorySection.TODAY -> R.string.workspace_today
        HistorySection.YESTERDAY -> R.string.workspace_yesterday
        HistorySection.WEEK -> R.string.workspace_week
        HistorySection.OLDER -> R.string.workspace_older
    }
