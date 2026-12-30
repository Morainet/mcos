package com.morainet.mcos.android.demo.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.voice.VoiceModel
import com.morainet.mcos.android.demo.voice.dictate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job

private enum class VoicePhase { IDLE, OFFER, DOWNLOAD, CAPTURE }

@Composable
internal fun VoiceInput(
    enabled: Boolean,
    onResult: (String) -> Unit,
    composer: @Composable RowScope.(microphone: @Composable () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val root = context.noBackupFilesDir
    val focus = LocalFocusManager.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val result by rememberUpdatedState(onResult)
    var phase by remember { mutableStateOf(VoicePhase.IDLE) }
    var notice by remember { mutableIntStateOf(0) }
    var progress by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notice = R.string.voice_permission
        else if (enabled) phase = VoicePhase.CAPTURE
    }
    fun start() {
        focus.clearFocus()
        when {
            !VoiceModel.directory(root).isDirectory -> phase = VoicePhase.OFFER
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ->
                permission.launch(Manifest.permission.RECORD_AUDIO)
            else -> phase = VoicePhase.CAPTURE
        }
    }
    fun cancel() { phase = VoicePhase.IDLE }
    BackHandler(phase == VoicePhase.CAPTURE || phase == VoicePhase.DOWNLOAD) { cancel() }
    if (notice != 0) {
        AgentDialog(stringResource(R.string.voice_title), { notice = 0 }) { Text(stringResource(notice)) }
    }
    if (!enabled && phase != VoicePhase.IDLE) {
        LaunchedEffect(Unit) { cancel() }
    }
    when {
        enabled && phase == VoicePhase.CAPTURE -> {
            var seconds by remember { mutableIntStateOf(-1) }
            var preview by remember { mutableStateOf("") }
            val wave = remember { VoiceWave() }
            var finishing by remember { mutableStateOf(false) }
            val finish = remember { CompletableDeferred<Unit>() }
            LaunchedEffect(lifecycle) {
                val capture = coroutineContext.job
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_PAUSE) {
                        capture.cancel()
                        cancel()
                    }
                }
                lifecycle.addObserver(observer)
                try {
                    lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
                    if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        notice = R.string.voice_permission
                    } else {
                        val spoken = dictate(
                            VoiceModel.directory(root),
                            finished = { finish.isCompleted },
                            meter = { level, elapsed ->
                                wave.push(level)
                                seconds = elapsed
                            },
                            preview = { preview = it },
                        )
                        if (phase == VoicePhase.CAPTURE) {
                            if (spoken.isBlank()) notice = R.string.voice_empty else result(spoken)
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: SecurityException) {
                    notice = R.string.voice_permission
                } catch (_: Exception) {
                    notice = R.string.voice_unavailable
                } catch (_: LinkageError) {
                    notice = R.string.voice_unavailable
                } finally {
                    lifecycle.removeObserver(observer)
                }
                cancel()
            }
            when {
                seconds < 0 -> VoiceProgress(stringResource(R.string.voice_loading), ::cancel)
                finishing -> VoiceProgress(stringResource(R.string.voice_finishing), ::cancel)
                else -> RecordingControls(seconds, preview, wave, ::cancel) {
                    finishing = true
                    finish.complete(Unit)
                }
            }
        }
        enabled && phase == VoicePhase.DOWNLOAD -> {
            LaunchedEffect(Unit) {
                try {
                    VoiceModel.prepare(root) { progress = it }
                    cancel()
                    // Download can outlast the user's attention. Never auto-start the microphone.
                    notice = R.string.voice_ready
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    cancel()
                    notice = R.string.voice_download_failed
                }
            }
            VoiceProgress(stringResource(R.string.voice_progress, progress), ::cancel)
        }
        else -> {
            Row(Modifier.fillMaxWidth().padding(3.dp), verticalAlignment = Alignment.Bottom) {
                composer {
                    IconButton(onClick = ::start, enabled = enabled) {
                        Icon(Icons.Outlined.Mic, stringResource(R.string.voice_title), Modifier.size(23.dp))
                    }
                }
            }
            if (phase == VoicePhase.OFFER) {
                AgentDialog(stringResource(R.string.voice_download_title), ::cancel, actions = {
                    DialogActions(stringResource(R.string.voice_download), ::cancel, {
                        progress = 0
                        phase = VoicePhase.DOWNLOAD
                    })
                }) { Text(stringResource(R.string.voice_explanation)) }
            }
        }
    }
}

@Composable
private fun VoiceProgress(status: String, cancel: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = cancel) { Icon(Icons.Default.Close, stringResource(R.string.workspace_cancel)) }
        Text(status, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        CircularProgressIndicator(Modifier.padding(14.dp).size(20.dp), strokeWidth = 2.dp)
    }
}

/** Only the canvas observes these snapshots. Keep amplitude history, never audio. */
internal class VoiceWave {
    var levels by mutableStateOf(FloatArray(96))
        private set

    fun push(level: Float) {
        val old = levels
        val next = old.copyInto(FloatArray(old.size), endIndex = old.lastIndex, destinationOffset = 1)
        next[0] = maxOf(level, old[0] * 0.58f)
        levels = next
    }
}

@Composable
internal fun RecordingControls(
    seconds: Int,
    preview: String,
    wave: VoiceWave,
    cancel: () -> Unit,
    done: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val listening = stringResource(R.string.voice_listening, seconds)
    Column(Modifier.fillMaxWidth().padding(3.dp)) {
        Text(
            preview.ifBlank { stringResource(R.string.voice_speak) },
            Modifier.padding(start = 17.dp, end = 17.dp, top = 10.dp),
            color = if (preview.isBlank()) colors.onSurfaceVariant else colors.onSurface,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.StartEllipsis,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = cancel) {
                Icon(
                    Icons.Default.Close, stringResource(R.string.workspace_cancel),
                    Modifier.size(34.dp).background(colors.surfaceVariant, CircleShape).padding(7.dp),
                )
            }
            Canvas(Modifier.weight(1f).height(30.dp).padding(horizontal = 6.dp)) {
                val levels = wave.levels
                val bars = (size.width / 4.5.dp.toPx()).toInt().coerceIn(1, levels.size)
                val step = size.width / bars
                val stroke = 2.5.dp.toPx()
                for (i in 0 until bars) {
                    val x = size.width - (i + 0.5f) * step
                    val level = levels[i]
                    val half = (size.height - stroke) * level / 2f
                    val color = colors.primary.copy(alpha = (0.24f + level * 1.25f).coerceAtMost(1f))
                    if (half < 0.5f) drawCircle(color, stroke / 2, Offset(x, center.y))
                    else drawLine(
                        color, Offset(x, center.y - half), Offset(x, center.y + half), stroke, StrokeCap.Round,
                    )
                }
            }
            Box(Modifier.size(6.dp).background(colors.error, CircleShape))
            Text(
                "%d:%02d".format(seconds / 60, seconds % 60),
                Modifier.padding(start = 5.dp, end = 3.dp).semantics { contentDescription = listening },
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            )
            IconButton(onClick = done) {
                Box(Modifier.size(36.dp).background(colors.onSurface, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Check, stringResource(R.string.voice_done), tint = colors.surface)
                }
            }
        }
    }
}
