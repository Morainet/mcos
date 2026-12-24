package com.morainet.mcos.android.demo.chat

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.McosSpace
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.ui.McosToolbarButton

@Composable
internal fun TaskComposer(
    taskId: String,
    text: String,
    enabled: Boolean,
    canRun: Boolean,
    running: Boolean,
    compact: Boolean,
    editor: FocusRequester,
    attachment: @Composable () -> Unit,
    onOpenQuickTasks: () -> Unit,
    onTextChange: (String) -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
) {
    // Preserve IME composition during typing. Externally supplied drafts start with the caret at the end.
    var editing by remember(taskId) { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    val value = if (editing.text == text) editing else TextFieldValue(text, TextRange(text.length))
    SideEffect { if (editing.text != text) editing = value }
    val colors = MaterialTheme.colorScheme
    val prompt = stringResource(R.string.composer_prompt)
    val canAct = running || canRun
    val sendColor by animateColorAsState(
        when {
            running -> colors.onSurface
            canRun -> colors.primary
            else -> colors.outline.copy(alpha = .24f)
        },
        label = "composerSendColor",
    )
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = McosSpace.md),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceVariant,
    ) {
        Column {
            attachment()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                McosToolbarButton(
                    Icons.Default.Add, stringResource(R.string.composer_quick_tasks), onOpenQuickTasks,
                )
                BasicTextField(
                    value = value,
                    onValueChange = { next ->
                        val changed = next.text != editing.text
                        editing = next
                        if (changed) onTextChange(next.text)
                    },
                    enabled = enabled,
                    modifier = Modifier.weight(1f).focusRequester(editor).semantics { contentDescription = prompt },
                    cursorBrush = SolidColor(colors.primary),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    maxLines = if (compact) 2 else 6,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onRun() }),
                    decorationBox = { field ->
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = McosSpace.lg),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (text.isEmpty()) {
                                Text(
                                    prompt,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            field()
                        }
                    },
                )
                IconButton(onClick = if (running) onStop else onRun, enabled = canAct) {
                    Box(
                        Modifier.size(36.dp).background(sendColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (running) Icons.Default.Stop else Icons.Default.ArrowUpward,
                            stringResource(if (running) R.string.composer_stop else R.string.composer_send),
                            tint = when {
                                running -> colors.surface
                                canRun -> colors.onPrimary
                                else -> colors.onSurfaceVariant
                            },
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
        }
    }
}
