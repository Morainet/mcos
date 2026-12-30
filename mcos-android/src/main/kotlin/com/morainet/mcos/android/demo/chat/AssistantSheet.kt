package com.morainet.mcos.android.demo.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsItem

@Composable
internal fun AssistantSheet(enabled: Boolean, dismiss: () -> Unit, onScreen: () -> Unit, submit: (String) -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    val editor = remember { FocusRequester() }
    AgentPanel(
        stringResource(R.string.assistant_name), dismiss,
        subtitle = stringResource(R.string.assistant_hint),
        footer = {
            TaskComposer(
                taskId = "assistant", text = draft, enabled = enabled, canRun = enabled && draft.isNotBlank(),
                running = false, compact = true, editor = editor, attachment = {}, onOpenQuickTasks = null,
                onTextChange = { draft = it }, onRun = { if (draft.isNotBlank()) submit(draft.trim()) },
                onStop = {}, onEditorAttached = { typing = it }, resending = false,
            )
        },
    ) {
        SettingsGroup {
            SettingsItem(
                title = stringResource(R.string.screen_title),
                enabled = enabled && typing && draft.isEmpty(), onClick = onScreen,
            )
            listOf(
                R.string.calendar_example, R.string.assistant_adjust, R.string.assistant_calc, R.string.assistant_status, R.string.assistant_bt, R.string.assistant_multi,
            ).forEach { id ->
                val example = stringResource(id)
                SettingsItem(title = example, enabled = enabled && typing && draft.isEmpty(), onClick = { draft = example })
            }
        }
    }
}
