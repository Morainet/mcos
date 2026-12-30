package com.morainet.mcos.android.demo.chat

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.control.PhoneCommand
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsItem

@Composable
internal fun PhoneControlMenu(dismiss: () -> Unit, choose: (String) -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(false) }
    LifecycleResumeEffect(context) {
        selected = Build.VERSION.SDK_INT >= 29 &&
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
        onPauseOrDispose { }
    }
    AgentPanel(stringResource(R.string.control_title), dismiss, subtitle = stringResource(R.string.control_hint)) {
        SettingsGroup {
            SettingsItem(
                title = stringResource(R.string.assistant_title),
                description = stringResource(if (selected) R.string.assistant_enabled else R.string.assistant_setup),
                onClick = {
                    val request = if (Build.VERSION.SDK_INT >= 29 && !selected) {
                        context.getSystemService(RoleManager::class.java)
                            ?.takeIf { it.isRoleAvailable(RoleManager.ROLE_ASSISTANT) }
                            ?.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
                    } else null
                    try {
                        context.startActivity(request ?: Intent(Settings.ACTION_VOICE_INPUT_SETTINGS))
                    } catch (_: Exception) {
                        Toast.makeText(context, R.string.assistant_setup, Toast.LENGTH_LONG).show()
                    }
                },
            )
        }
        Text(stringResource(R.string.control_system), style = MaterialTheme.typography.labelLarge)
        SettingsGroup {
            listOf(
                "打开计算器", "打开蓝牙设置", "把媒体音量调到30%", "把屏幕亮度调到50%",
                "媒体音量调低一档", "屏幕亮一点", "撤销上次调节",
            ).forEach {
                SettingsItem(title = it, onClick = { choose(it) })
            }
        }

    }
}

@Composable
internal fun PhoneConfirmation(command: PhoneCommand, request: String, dismiss: () -> Unit, confirm: () -> Unit) {
    if (command is PhoneCommand.Undo && command.change == null) {
        AgentDialog(stringResource(R.string.control_title), dismiss) { Text(stringResource(R.string.control_undo_missing)) }
        return
    }
    if (command == PhoneCommand.InvalidLevel) {
        AgentDialog(stringResource(R.string.control_title), dismiss) { Text(stringResource(R.string.control_bounds)) }
        return
    }
    AgentDialog(stringResource(R.string.control_confirm), dismiss, actions = {
        DialogActions(stringResource(R.string.control_run), dismiss, confirm)
    }) {
        Text(request, style = MaterialTheme.typography.titleMedium)
        if (command is PhoneCommand.Adjust) {
            Text(stringResource(
                if (command.brightness) R.string.control_adjust_light else R.string.control_adjust_media,
                command.delta,
            ))
        }
        if (command is PhoneCommand.Undo) {
            val target = command.change?.before ?: return@AgentDialog
            Text(when {
                target.auto -> stringResource(R.string.control_restore_auto)
                target.brightness -> stringResource(R.string.control_plan_light, target.percent)
                else -> stringResource(R.string.control_restore_volume, target.value, target.max)
            })
        }
        val hint = when {
            command is PhoneCommand.Undo -> R.string.control_undo_hint
            command is PhoneCommand.Adjust && command.brightness -> R.string.control_light_warning
            command is PhoneCommand.Adjust -> R.string.control_volume_warning
            command is PhoneCommand.Level && command.brightness -> R.string.control_light_warning
            command is PhoneCommand.Level -> R.string.control_volume_warning
            else -> R.string.control_open_warning
        }
        Text(stringResource(hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
