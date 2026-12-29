package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.TaskAction
import com.morainet.mcos.android.demo.shell.TaskHistoryEntry
import com.morainet.mcos.android.demo.shell.TaskHistoryStatus
import com.morainet.mcos.android.demo.ui.SettingsDivider

private enum class MenuPage { ACTIONS, RENAME, DELETE }

@Composable
internal fun TaskMenu(
    entry: TaskHistoryEntry,
    dismiss: () -> Unit,
    rename: (String, String) -> Unit,
    manage: (String, TaskAction) -> Unit,
) {
    var page by rememberSaveable(entry.id) { mutableStateOf(MenuPage.ACTIONS) }
    fun applyAction(action: TaskAction) {
        manage(entry.id, action)
        dismiss()
    }
    when (page) {
        MenuPage.RENAME -> RenameTaskDialog(entry, true, dismiss) {
            rename(entry.id, it)
            dismiss()
        }
        MenuPage.DELETE -> AgentDialog(
            title = stringResource(R.string.workspace_delete),
            dismiss = dismiss,
            actions = {
                DialogActions(stringResource(R.string.workspace_delete), dismiss,
                    { applyAction(TaskAction.DELETE) }, destructive = true)
            },
        ) { Text(stringResource(R.string.workspace_confirm_delete, entry.title)) }
        MenuPage.ACTIONS -> AgentDialog(entry.title, dismiss) {
            Column {
                if (!entry.archived) {
                    ActionRow(Icons.Outlined.PushPin, if (entry.pinned) R.string.workspace_unpin else R.string.workspace_pin) {
                        applyAction(if (entry.pinned) TaskAction.UNPIN else TaskAction.PIN)
                    }
                }
                ActionRow(Icons.Outlined.Edit, R.string.workspace_rename) { page = MenuPage.RENAME }
                ActionRow(
                    if (entry.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    if (entry.archived) R.string.workspace_restore else R.string.workspace_archive,
                ) { applyAction(if (entry.archived) TaskAction.RESTORE else TaskAction.ARCHIVE) }
                if (entry.status != TaskHistoryStatus.WAITING && entry.status != TaskHistoryStatus.RUNNING) {
                    SettingsDivider(inset = 0.dp)
                    ActionRow(Icons.Outlined.Delete, R.string.workspace_delete, destructive = true) {
                        page = MenuPage.DELETE
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: Int, destructive: Boolean = false, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = if (destructive) colors.error else colors.onSurface
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = click).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, Modifier.size(21.dp), tint = tint)
        Text(stringResource(label), color = tint, style = MaterialTheme.typography.bodyLarge)
    }
}
