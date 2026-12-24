package com.morainet.mcos.android.demo.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Description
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.LocalMcosDarkTheme
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.ui.McosToolbar
import com.morainet.mcos.android.demo.ui.McosToolbarButton
import com.morainet.mcos.android.demo.ui.SettingsDivider
import kotlin.math.roundToInt

@Composable
internal fun WorkspaceDrawer(
    ui: McosUiState,
    canSwitch: Boolean,
    onDismiss: () -> Unit,
    onNewTask: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onChangeDarkTheme: (Boolean) -> Unit,
    onRunSample: () -> Unit,
) {
    val dark = LocalMcosDarkTheme.current
    val palette = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val drawerWidth = minOf(maxWidth * 0.88f, 380.dp)
        val density = LocalDensity.current
        val widthPx = with(density) { drawerWidth.toPx() }
        val minimumFlingDistance = with(density) { 24.dp.toPx() }
        val flingVelocity = with(density) { 600.dp.toPx() }
        var dragOffset by remember { mutableFloatStateOf(0f) }
        var dragging by remember { mutableStateOf(false) }
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val entrance by animateFloatAsState(
            targetValue = if (entered) 1f else 0f,
            animationSpec = tween(200),
            label = "drawerEntrance",
        )
        val offset by animateFloatAsState(
            targetValue = dragOffset,
            animationSpec = if (dragging) snap() else spring(),
            label = "workspaceDrawerOffset",
        )
        val drag = rememberDraggableState { delta ->
            dragOffset = (dragOffset + delta).coerceIn(-widthPx, 0f)
        }

        val fraction = (1f + offset / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = .32f * entrance * fraction))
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
                .offset { IntOffset((offset - (1f - entrance) * widthPx).roundToInt(), 0) }
                .draggable(
                    state = drag,
                    orientation = Orientation.Horizontal,
                    reverseDirection = LocalLayoutDirection.current == LayoutDirection.Rtl,
                    onDragStarted = {
                        dragOffset = offset
                        dragging = true
                    },
                    onDragStopped = { velocity ->
                        val farEnough = dragOffset < -widthPx * 0.28f
                        val flungClosed = dragOffset < -minimumFlingDistance && velocity < -flingVelocity
                        if (farEnough || flungClosed) onDismiss() else dragOffset = 0f
                        dragging = false
                    },
                ),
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
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        DrawerAction(
                            stringResource(R.string.workspace_search), Icons.Default.Search,
                            palette.surfaceVariant, palette.onSurfaceVariant, onOpenSearch,
                        )
                        DrawerAction(
                            stringResource(R.string.workspace_new_chat), NewChatIcon,
                            palette.background, palette.onSurface, onNewTask, canSwitch,
                        )
                        DrawerAction(
                            stringResource(R.string.workspace_capabilities), Icons.Outlined.Widgets,
                            palette.background, palette.onSurface, onOpenCapabilities,
                        )
                        DrawerAction(
                            stringResource(R.string.workspace_inspection), Icons.Outlined.Description,
                            palette.background, palette.onSurface, onRunSample,
                            canSwitch && ui.taskResumeAtMs == null,
                            badge = stringResource(R.string.workspace_sample),
                        )
                        SettingsDivider(inset = 0.dp)
                        Row(
                            Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.workspace_recent),
                                Modifier.weight(1f).semantics { heading() },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onSurfaceVariant,
                            )
                            TextButton(onClick = onOpenHistory) {
                                Text(stringResource(R.string.workspace_history))
                            }
                        }
                        Column(Modifier.fillMaxWidth()) {
                            if (ui.taskHistory.isEmpty()) {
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
                            ui.taskHistory.take(12).forEach { task ->
                                val current = task.id == ui.activeTaskId
                                Text(
                                    task.title,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(McosRadius.sm))
                                        .background(if (current) palette.primaryContainer else Color.Transparent)
                                        .semantics { selected = current }
                                        .clickable(enabled = canSwitch) { onOpenTask(task.id) }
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
    badge: String? = null,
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
            if (badge != null) {
                Text(
                    badge,
                    Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
