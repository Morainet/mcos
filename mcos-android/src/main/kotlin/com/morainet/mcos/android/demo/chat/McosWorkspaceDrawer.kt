package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.morainet.mcos.android.demo.LocalMcosDarkTheme
import com.morainet.mcos.android.demo.McosRadius
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.McosUiState
import com.morainet.mcos.android.demo.ui.GroupedWorkspaceTheme
import com.morainet.mcos.android.demo.ui.IconBadge
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsNavigationRow

@Composable
internal fun WorkspaceDrawer(
    ui: McosUiState,
    canSwitch: Boolean,
    onDismiss: () -> Unit,
    onNewTask: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenCapabilities: () -> Unit,
    onChangeDarkTheme: (Boolean) -> Unit,
    onRunSample: () -> Unit,
) {
    val dark = LocalMcosDarkTheme.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0.32f)
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        GroupedWorkspaceTheme {
            val palette = MaterialTheme.colorScheme
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(R.string.workspace_close),
                        onClick = onDismiss,
                    ),
                )
                Surface(
                    modifier = Modifier.width(minOf(maxWidth * 0.88f, 380.dp)).fillMaxHeight(),
                    shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp),
                    color = palette.background,
                ) {
                    BoxWithConstraints(Modifier.safeDrawingPadding()) {
                        val compact = maxHeight < 570.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
                        Column(
                            Modifier.fillMaxSize()
                                .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(R.string.workspace_conversations),
                                    Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.headlineLarge,
                                )
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.background(palette.surface, RoundedCornerShape(50)),
                                ) {
                                    Icon(Icons.Default.Close, stringResource(R.string.workspace_close))
                                }
                            }
                            DrawerAction(
                                text = stringResource(R.string.workspace_search),
                                icon = Icons.Default.Search,
                                background = palette.surfaceVariant,
                                color = palette.onSurfaceVariant,
                                onClick = onOpenHistory,
                            )
                            DrawerAction(
                                text = stringResource(R.string.workspace_new_chat),
                                icon = Icons.Default.Add,
                                background = palette.surface,
                                color = palette.primary,
                                enabled = canSwitch,
                                onClick = onNewTask,
                            )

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
                            Column(
                                if (compact) Modifier.fillMaxWidth()
                                else Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            ) {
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
                                ui.taskHistory.take(4).forEach { task ->
                                    val current = task.id == ui.activeTaskId
                                    Text(
                                        task.title,
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(McosRadius.sm))
                                            .background(if (current) palette.surfaceVariant else Color.Transparent)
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
                            Text(
                                stringResource(R.string.workspace_settings),
                                modifier = Modifier.padding(start = 8.dp, top = 10.dp, bottom = 5.dp)
                                    .semantics { heading() },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onSurfaceVariant,
                            )
                            SettingsGroup {
                                val model = ui.selectedVendor
                                SettingsNavigationRow(
                                    title = stringResource(R.string.model_settings_title),
                                    icon = Icons.Default.Tune,
                                    onClick = onOpenModels,
                                    description = if (model.usable) model.model
                                        else stringResource(R.string.model_settings_unconfigured),
                                )
                                SettingsDivider(inset = 54.dp)
                                SettingsNavigationRow(
                                    title = stringResource(R.string.workspace_capabilities),
                                    icon = Icons.Default.Extension,
                                    onClick = onOpenCapabilities,
                                    description = stringResource(R.string.workspace_capabilities_detail),
                                )
                                SettingsDivider(inset = 54.dp)
                                Row(
                                    Modifier.fillMaxWidth()
                                        .toggleable(value = dark, role = Role.Switch, onValueChange = onChangeDarkTheme)
                                        .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(McosSpace.lg),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconBadge(Icons.Default.Palette, palette.primary, size = 30, iconSize = 16)
                                    Text(
                                        stringResource(R.string.workspace_dark_mode),
                                        Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Switch(checked = dark, onCheckedChange = null)
                                }
                                SettingsDivider(inset = 54.dp)
                                SettingsNavigationRow(
                                    title = stringResource(R.string.workspace_inspection),
                                    icon = Icons.Default.Description,
                                    onClick = onRunSample,
                                    enabled = canSwitch && ui.taskResumeAtMs == null,
                                    description = stringResource(R.string.workspace_inspection_detail),
                                )
                            }
                        }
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
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        shape = RoundedCornerShape(McosRadius.md),
        color = background,
        contentColor = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(McosSpace.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
