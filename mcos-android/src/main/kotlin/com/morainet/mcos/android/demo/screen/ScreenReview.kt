package com.morainet.mcos.android.demo.screen

import android.app.Activity
import androidx.activity.ComponentActivity
import android.content.Intent
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.chat.AgentDialog
import com.morainet.mcos.android.demo.chat.AgentPanel
import com.morainet.mcos.android.demo.chat.DialogActions
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsItem

@Composable
internal fun ScreenReview(
    requested: Boolean,
    dismiss: () -> Unit,
    enabled: Boolean,
    previousScreen: Boolean,
    configured: Boolean,
    schedule: (Bitmap, String) -> Unit,
    attach: (Bitmap, String) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val state by ScreenCaptureService.state.collectAsState()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val grant = result.data
        if (result.resultCode == Activity.RESULT_OK && grant != null) {
            try {
                context.startForegroundService(
                    Intent(context, ScreenCaptureService::class.java)
                        .putExtra(ScreenCaptureService.GRANT, grant)
                        .putExtra(ScreenCaptureService.PREVIOUS, previousScreen),
                )
                if (previousScreen && activity?.moveTaskToBack(true) != true) {
                    context.stopService(Intent(context, ScreenCaptureService::class.java))
                    ScreenCaptureService.state.value = CaptureState.Failed
                }
            } catch (_: Exception) {
                ScreenCaptureService.state.value = CaptureState.Failed
            }
        }
    }
    when (val current = state) {
        CaptureState.Idle -> if (requested) {
            AgentDialog(stringResource(R.string.screen_title), dismiss, actions = {
                DialogActions(stringResource(R.string.screen_start), dismiss, {
                    dismiss()
                    try {
                        launcher.launch(context.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
                    } catch (_: Exception) {
                        ScreenCaptureService.state.value = CaptureState.Failed
                    }
                })
            }) { Text(stringResource(if (previousScreen) R.string.screen_previous else R.string.screen_explain)) }
        }
        is CaptureState.Waiting -> {
            AgentDialog(stringResource(R.string.screen_countdown, current.seconds), {
                context.stopService(Intent(context, ScreenCaptureService::class.java))
            }) { Text(stringResource(R.string.screen_switch)) }
        }
        CaptureState.Failed -> AgentDialog(stringResource(R.string.screen_title), ScreenCaptureService::clear) {
            Text(stringResource(R.string.screen_failed))
        }
        is CaptureState.Review -> AgentPanel(
            stringResource(R.string.screen_review), ScreenCaptureService::clear,
            subtitle = stringResource(R.string.screen_privacy),
        ) {
            LaunchedEffect(current) {
                activity?.repeatOnLifecycle(Lifecycle.State.RESUMED) { ScreenCaptureService.reviewed() }
            }
            Image(
                current.image.asImageBitmap(), stringResource(R.string.screen_review),
                Modifier.fillMaxWidth().heightIn(max = 226.dp),
            )
            var error by remember(current) { mutableStateOf(false) }
            if (error) Text(stringResource(R.string.screen_model), color = MaterialTheme.colorScheme.error)
            SettingsGroup {
                listOf(
                    R.string.screen_calendar to R.string.calendar_screen_prompt,
                    R.string.calendar_alarm to R.string.calendar_alarm_prompt,
                ).forEach { (label, prompt) ->
                    val goal = stringResource(prompt)
                    SettingsItem(title = stringResource(label), enabled = enabled, onClick = {
                        if (!configured) error = true
                        else if (ScreenCaptureService.state.value === current) {
                            ScreenCaptureService.clear()
                            schedule(current.image, goal)
                        }
                    })
                }
                listOf(
                    R.string.screen_summary to R.string.screen_summary_prompt,
                    R.string.photo_extract to R.string.photo_extract_prompt,
                    R.string.photo_translate to R.string.photo_translate_prompt,
                    R.string.screen_custom to null,
                ).forEach { (label, prompt) ->
                    val question = if (prompt == null) "" else stringResource(prompt)
                    SettingsItem(title = stringResource(label), enabled = enabled, onClick = {
                        if (ScreenCaptureService.state.value === current) {
                            ScreenCaptureService.clear()
                            attach(current.image, question)
                        }
                    })
                }
            }
            Text(stringResource(R.string.screen_expire), style = MaterialTheme.typography.bodySmall)
        }
    }
}
