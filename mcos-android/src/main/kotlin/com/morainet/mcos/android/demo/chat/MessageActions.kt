package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.ReplyInfo
import com.morainet.mcos.android.demo.shell.VersionPreview

@Composable
internal fun MessageMenu(text: String, dismiss: () -> Unit, select: () -> Unit, edit: (() -> Unit)?) {
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    DropdownMenu(
        expanded = true,
        onDismissRequest = dismiss,
        offset = DpOffset(0.dp, 6.dp),
        modifier = Modifier.width(if (edit == null) 168.dp else 252.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = colors.surface,
        shadowElevation = 8.dp,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (edit != null) MenuAction(Icons.Outlined.Edit, R.string.message_edit, edit)
            MenuAction(Icons.Outlined.ContentCopy, R.string.message_copy) {
                clipboard.setText(AnnotatedString(text))
                dismiss()
            }
            MenuAction(Icons.Outlined.SelectAll, R.string.message_select, select)
        }
    }
}

@Composable
private fun RowScope.MenuAction(icon: ImageVector, label: Int, action: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = action)
            .heightIn(min = 52.dp).padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, Modifier.size(20.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

internal val ReplyButtonSize = Modifier.width(40.dp)

@Composable
internal fun ReplyDetails(info: ReplyInfo) {
    if (info.totalMs == null && info.firstTextMs == null) return
    var open by remember { mutableStateOf(false) }
    val label = stringResource(R.string.message_details)
    IconButton(modifier = ReplyButtonSize, onClick = { open = true }) {
        Icon(Icons.Outlined.Info, label, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        AgentPanel(label, { open = false }) {
            info.firstTextMs?.let { Text(stringResource(R.string.reply_first_text, elapsed(it))) }
            info.totalMs?.let { Text(stringResource(R.string.reply_total, elapsed(it))) }
        }
    }
}

@Composable
internal fun MessageVersions(
    id: Long,
    ids: List<Long>,
    enabled: Boolean,
    switch: (Long, Long) -> Unit,
    previews: (Long) -> Map<Long, VersionPreview>,
) {
    val index = ids.indexOf(id)
    if (index < 0 || ids.size < 2) return
    var open by remember(id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val title = stringResource(R.string.message_versions)
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(modifier = ReplyButtonSize, onClick = { switch(id, ids[index - 1]) }, enabled = enabled && index > 0) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.message_previous), Modifier.size(18.dp))
        }
        Text(
            "${index + 1} / ${ids.size}",
            Modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled, onClickLabel = title) { open = true }
                .background(colors.onSurface.copy(alpha = .055f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
        )
        IconButton(modifier = ReplyButtonSize, onClick = { switch(id, ids[index + 1]) }, enabled = enabled && index < ids.lastIndex) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.message_next), Modifier.size(18.dp))
        }
    }
    if (open && enabled) {
        val choices = remember(id, ids) { previews(id) }
        AgentPanel(title, { open = false }) {
            Column {
                for (i in ids.indices.reversed()) {
                    val target = ids[i]
                    val preview = choices[target] ?: continue
                    val current = target == id
                    val label = stringResource(R.string.message_version_label, i + 1)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .semantics { selected = current }
                            .clickable {
                                open = false
                                if (!current) switch(id, target)
                            }.padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(30.dp).background(
                                if (current) colors.primaryContainer else colors.surfaceContainer, CircleShape,
                            ).semantics { contentDescription = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                (i + 1).toString(), style = MaterialTheme.typography.labelMedium,
                                color = if (current) colors.onPrimaryContainer else colors.onSurfaceVariant,
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(preview.question, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            Text(preview.answer ?: stringResource(R.string.message_no_answer),
                                maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (current) Icon(Icons.Default.Check, null, Modifier.size(19.dp), tint = colors.primary)
                        else Box(Modifier.size(19.dp))
                    }
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 42.dp), color = colors.outlineVariant.copy(alpha = .45f))
                }
            }
        }
    }
}
