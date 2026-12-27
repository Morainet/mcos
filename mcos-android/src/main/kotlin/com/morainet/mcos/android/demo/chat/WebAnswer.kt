package com.morainet.mcos.android.demo.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.shell.SearchSource
import com.morainet.mcos.android.demo.shell.SearchTrace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun WebChip(tavily: Boolean, length: Int, settings: () -> Unit, close: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f, fill = false).clickable(onClick = settings).padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Public, null, Modifier.size(18.dp))
                Column {
                    Text(stringResource(R.string.web_chip), style = MaterialTheme.typography.labelLarge)
                    Text(stringResource(when {
                        length > 300 -> R.string.web_long
                        tavily -> R.string.web_tavily
                        else -> R.string.web_public
                    }), style = MaterialTheme.typography.labelSmall)
                }
            }
            IconButton(onClick = close) { Icon(Icons.Default.Close, stringResource(R.string.web_off), Modifier.size(18.dp)) }
        }
    }
}

@Composable
internal fun WebSettings(tavily: Boolean, dismiss: () -> Unit, save: suspend (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun update(value: String) {
        busy = true
        scope.launch {
            try {
                save(value)
                dismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
                busy = false
            }
        }
    }
    AgentPanel(stringResource(R.string.web_title), dismiss, footer = {
        DialogActions(stringResource(R.string.web_save), dismiss, { update(key.trim()) },
            enabled = !busy && key.trim().matches(Regex("tvly-[A-Za-z0-9_-]{8,256}")))
    }) {
        Text(stringResource(R.string.web_help), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Tavily API Key") }, visualTransformation = PasswordVisualTransformation())
        if (failed) Text(stringResource(R.string.web_save_error), color = MaterialTheme.colorScheme.error)
        if (tavily) TextButton(onClick = { update("") }, enabled = !busy) { Text(stringResource(R.string.web_clear)) }
    }
}

private val citation = Regex("""\[(\d+)](?:\([^)\n]*\))?""")

internal fun citedText(text: String, count: Int, styles: TextLinkStyles, select: (Int) -> Unit) = buildAnnotatedString {
    var start = 0
    for (match in citation.findAll(text)) {
        append(text.substring(start, match.range.first))
        val number = match.groupValues[1].toIntOrNull() ?: 0
        if (number in 1..count) {
            withLink(LinkAnnotation.Clickable(number.toString(), styles) { select(number) }) { append(" [$number]") }
        }
        start = match.range.last + 1
    }
    append(text.substring(start))
}

@Composable
internal fun WebAnswer(text: String, trace: SearchTrace) {
    var selected by remember(trace) { mutableStateOf<Int?>(null) }
    val colors = MaterialTheme.colorScheme
    val styles = TextLinkStyles(SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold))
    val label = stringResource(R.string.web_sources, trace.sources.size)
    if (text.isNotBlank()) {
        SelectionContainer {
            Text(citedText(text, trace.sources.size, styles) { selected = it }, style = MaterialTheme.typography.bodyLarge)
        }
    }
    Surface(onClick = { selected = 0 }, shape = CircleShape, color = colors.surfaceVariant) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Public, null, Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
    selected?.let { active ->
        AgentPanel(label, { selected = null }) {
            trace.sources.withIndex().sortedByDescending { it.index + 1 == active }.forEach { (index, source) ->
                SourceRow(index + 1, source) { selected = null }
            }
        }
    }
}

@Composable
internal fun SourceRow(number: Int, source: SearchSource, compact: Boolean = false, onOpen: () -> Unit = {}) {
    val handler = rememberWebHandler()
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable {
        handler.openUri(source.url)
        onOpen()
    }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("[$number]", color = colors.primary, style = MaterialTheme.typography.labelLarge)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(source.domain, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text(source.title, style = MaterialTheme.typography.titleSmall, maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis)
            if (!compact) Text(source.snippet, style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
    }
}
