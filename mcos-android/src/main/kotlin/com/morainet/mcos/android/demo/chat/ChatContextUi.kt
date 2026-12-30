package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.ChatDocument
import com.morainet.mcos.android.demo.shell.EXCERPT_SIZE
import com.morainet.mcos.android.demo.shell.MAX_NOTES
import com.morainet.mcos.android.demo.shell.MAX_NOTE_LENGTH
import com.morainet.mcos.android.demo.ui.McosSwitch

@Composable
internal fun DocumentChip(
    document: ChatDocument,
    enabled: Boolean,
    remove: () -> Unit,
    suggest: ((String) -> Unit)?,
) {
    var preview by remember(document) { mutableStateOf(false) }
    val info = when {
        document.truncated -> R.string.doc_partial
        document.text.length > EXCERPT_SIZE -> R.string.doc_excerpt
        else -> R.string.doc_chars
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).clickable { preview = true }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.Description, stringResource(R.string.doc_preview), tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(document.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(info, document.text.length), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = remove, enabled = enabled) {
            Icon(Icons.Default.Close, stringResource(R.string.doc_remove))
        }
    }
    if (preview) {
        val type = document.name.substringAfterLast('.', "").uppercase()
        AgentPanel(
            document.name.substringBeforeLast('.').ifBlank { document.name },
            dismiss = { preview = false },
            subtitle = "$type  ·  " + stringResource(info, document.text.length),
            footer = if (suggest == null) null else ({
                AttachmentSuggestions(true) {
                    preview = false
                    suggest(it)
                }
            }),
        ) {
            DocumentBody(document)
        }
    }
}

@Composable
internal fun AttachmentSuggestions(document: Boolean, suggest: (String) -> Unit) {
    val prompts = if (document) listOf(
        R.string.doc_summary_action to R.string.doc_default,
        R.string.doc_points_action to R.string.doc_points,
        R.string.doc_tasks_action to R.string.doc_tasks,
    ) else listOf(
        R.string.photo_identify to R.string.photo_identify_prompt,
        R.string.photo_extract to R.string.photo_extract_prompt,
        R.string.photo_translate to R.string.photo_translate_prompt,
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        prompts.forEach { (label, prompt) ->
            val question = stringResource(prompt)
            SuggestionChip(
                onClick = { suggest(question) },
                label = { Text(stringResource(label)) },
                shape = RoundedCornerShape(50),
            )
        }
    }
}

@Composable
internal fun MemoriesSheet(
    notes: List<String>,
    enabled: Boolean,
    update: (List<String>, Boolean) -> Unit,
    dismiss: () -> Unit,
) {
    var editing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    editing?.let { original ->
        NoteEditor(notes, original, original, { editing = null }) {
            update(it, enabled)
            editing = null
        }
        return
    }
    deleting?.let { note ->
        val cancel = { deleting = null }
        AgentDialog(
            title = stringResource(R.string.notes_delete), dismiss = cancel,
            actions = {
                DialogActions(stringResource(R.string.notes_delete), cancel, {
                    update(notes - note, enabled)
                    deleting = null
                }, destructive = true)
            },
        ) {
            Text(note, style = type.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.notes_remove_confirm), style = type.bodySmall, color = colors.onSurfaceVariant)
        }
        return
    }
    AgentPanel(stringResource(R.string.notes_title), dismiss, footer = {
        Button(onClick = { editing = "" }, enabled = notes.size < MAX_NOTES,
            colors = ButtonDefaults.buttonColors(containerColor = colors.onSurface, contentColor = colors.surface),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Default.Add, null, Modifier.padding(end = 6.dp).size(20.dp))
            Text(stringResource(R.string.notes_new))
        }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.notes_use), Modifier.weight(1f), style = type.bodyLarge)
            McosSwitch(checked = enabled, onCheckedChange = { update(notes, it) })
        }
        Text(stringResource(R.string.notes_explain), style = type.bodySmall, color = colors.onSurfaceVariant)
        HorizontalDivider(color = colors.outlineVariant)
        if (notes.isEmpty()) {
            Text(stringResource(R.string.notes_empty), Modifier.padding(vertical = 10.dp),
                color = colors.onSurfaceVariant, style = type.bodyMedium)
        }
        notes.forEach { note ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.BookmarkBorder, null, Modifier.padding(end = 10.dp).size(20.dp), tint = colors.onSurfaceVariant)
                Text(note, Modifier.weight(1f), style = type.bodyMedium)
                IconButton(onClick = { editing = note }) {
                    Icon(Icons.Outlined.Edit, stringResource(R.string.notes_edit), Modifier.size(19.dp), tint = colors.onSurfaceVariant)
                }
                IconButton(onClick = { deleting = note }) {
                    Icon(Icons.Outlined.Delete, stringResource(R.string.notes_delete), Modifier.size(19.dp), tint = colors.onSurfaceVariant)
                }
            }
        }

    }
}

@Composable
internal fun NoteEditor(
    notes: List<String>,
    original: String,
    initial: String,
    dismiss: () -> Unit,
    save: (List<String>) -> Unit,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    val remaining = notes - original
    val valid = text.trim().length in 1..MAX_NOTE_LENGTH && remaining.size < MAX_NOTES && text.trim() !in remaining
    val title = when {
        original.isNotEmpty() -> R.string.notes_edit
        initial.isEmpty() -> R.string.notes_new
        else -> R.string.notes_confirm
    }
    AgentDialog(
        title = stringResource(title), dismiss = dismiss,
        actions = { DialogActions(stringResource(R.string.notes_save), dismiss, { save(listOf(text.trim()) + remaining) }, valid) },
    ) {
        DialogField(text, { text = it }, stringResource(R.string.notes_prompt), MAX_NOTE_LENGTH)
        val issue = when {
            text.trim() in remaining -> R.string.notes_duplicate
            remaining.size >= MAX_NOTES -> R.string.notes_limit
            else -> null
        }
        Text(stringResource(issue ?: R.string.notes_explain),
            color = if (issue == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall)
    }
}
