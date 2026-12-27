package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material3.Surface
import androidx.compose.material.icons.outlined.Public
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.LlmVendorUi
import com.morainet.mcos.android.demo.ui.SettingsDivider
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsNavigationRow

@Composable
internal fun QuickTaskMenu(
    canRunSample: Boolean,
    documentName: String?,
    canSearch: Boolean,
    onSearch: () -> Unit,
    onRemoveDocument: () -> Unit,
    canAttachImage: Boolean,
    canAttachDocument: Boolean,
    onDocument: () -> Unit,
    onMemory: () -> Unit,
    onDismiss: () -> Unit,
    onAttachImage: () -> Unit,
    onRunSample: () -> Unit,
    onStreamPreview: (() -> Unit)?,
) {
    var more by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    AgentPanel(stringResource(R.string.web_tools), onDismiss) {
        if (documentName != null) {
            Text(documentName, style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.web_file_hint), style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant)
            QuickAction(Icons.Outlined.AttachFile, R.string.doc_remove, canRunSample, onRemoveDocument)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AttachmentAction(Icons.Outlined.Photo, R.string.chat_attach, canAttachImage, onAttachImage, Modifier.weight(1f))
                AttachmentAction(Icons.Outlined.AttachFile, R.string.doc_attach, canAttachDocument, onDocument, Modifier.weight(1f))
            }
            QuickAction(Icons.Outlined.Public, R.string.web_title, canSearch, onSearch)
        }
        QuickAction(Icons.Default.BookmarkBorder, R.string.notes_title, canRunSample, onMemory)
        SettingsDivider()
        if (!more) {
            QuickAction(Icons.Outlined.MoreHoriz, R.string.chat_more_actions, true, { more = true })
        } else {
            if (onStreamPreview != null) {
                QuickAction(Icons.Default.AutoAwesome, R.string.reply_preview_title, canRunSample, onStreamPreview)
            }
            QuickAction(Icons.AutoMirrored.Outlined.FactCheck, R.string.workspace_inspection, canRunSample, onRunSample)
        }
    }
}

@Composable
private fun AttachmentAction(icon: ImageVector, label: Int, enabled: Boolean, action: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = action, enabled = enabled, modifier = modifier, shape = RoundedCornerShape(18.dp),
        color = colors.surfaceVariant, contentColor = colors.onSurface.copy(alpha = if (enabled) 1f else 0.38f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, Modifier.size(25.dp))
            Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: Int, enabled: Boolean, action: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label), style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = { Icon(icon, null, Modifier.size(22.dp)) },
        enabled = enabled, onClick = action,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
    )
}

@Composable
internal fun ModelPickerSheet(
    vendors: List<LlmVendorUi>,
    currentId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onSettings: () -> Unit,
) {
    AgentPanel(stringResource(R.string.chat_models), onDismiss) {
        val available = vendors.filter { it.usable }
        SettingsGroup {
            available.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().clickable { onSelect(row.vendor.id) }.padding(McosSpace.xl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(row.model, style = MaterialTheme.typography.titleMedium)
                        Text(
                            row.vendor.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (row.vendor.id == currentId) {
                        Icon(Icons.Default.Check, stringResource(R.string.chat_selected),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                SettingsDivider()
            }
            SettingsNavigationRow(
                stringResource(R.string.model_settings_title), Icons.Default.Tune, onSettings,
                description = stringResource(R.string.model_settings_intro),
            )
        }
    }
}
