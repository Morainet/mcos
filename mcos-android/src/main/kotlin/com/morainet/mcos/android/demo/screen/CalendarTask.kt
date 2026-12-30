package com.morainet.mcos.android.demo.screen

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import com.morainet.mcos.android.demo.chat.TaskComposer
import com.morainet.mcos.android.demo.control.CalendarRevision
import com.morainet.mcos.android.demo.control.CalendarRequestException
import com.morainet.mcos.llm.OpenAiLlmProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.android.demo.chat.AgentPanel
import com.morainet.mcos.android.demo.control.CalendarEntry
import com.morainet.mcos.android.demo.control.CalendarResult
import com.morainet.mcos.android.demo.control.CalendarTarget
import com.morainet.mcos.android.demo.control.CalendarTool
import com.morainet.mcos.android.demo.shell.ToolStatus
import com.morainet.mcos.android.demo.ui.SettingsGroup
import com.morainet.mcos.android.demo.ui.SettingsItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class CalendarTask : ViewModel() {
    var event by mutableStateOf<ScreenEvent?>(null)
        private set
    private var original: ScreenEvent? = null
    val modified get() = original != event
    var error by mutableStateOf<CalendarProblem?>(null)
        private set

    var instruction by mutableStateOf("")
        private set
    var revising by mutableStateOf(false)
        private set
    var revisionError by mutableStateOf<Int?>(null)
        private set
    var versions by mutableStateOf<List<Pair<String, ScreenEvent>>>(emptyList())
        private set
    private var revisionJob: Job? = null
    val canConfirm get() = !busy && !revising && error == null && instruction.isBlank()

    fun type(value: String) {
        if (revising || busy || result != null || event == null) return
        instruction = value
        revisionError = if (value.length > 400) R.string.revise_limit else null
    }

    fun revise(provider: OpenAiLlmProvider?, onApplied: (String, ScreenEvent) -> Unit) {
        val before = event ?: return
        val request = instruction.trim()
        if (busy || revising || result != null || request.isEmpty() || instruction.length > 400) return
        if (provider == null) {
            revisionError = R.string.calendar_error
            return
        }
        revising = true
        revisionError = null
        revisionJob = viewModelScope.launch {
            try {
                val updated = CalendarRevision.propose(provider, before, request)
                ensureActive()
                if (updated == null) {
                    revisionError = R.string.revise_unclear
                } else {
                    versions = (versions + (request to before)).takeLast(10)
                    event = updated
                    error = null
                    instruction = ""
                    onApplied(request, updated)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: CalendarRequestException) {
                revisionError = if (failure.quota) R.string.calendar_quota else R.string.calendar_error
            } catch (_: Exception) {
                revisionError = R.string.calendar_error
            } finally {
                revising = false
                revisionJob = null
            }
        }
    }

    fun stopRevision() { revisionJob?.cancel() }

    fun undoRevision() {
        if (busy || revising || result != null || versions.isEmpty()) return
        edit(versions.last().second)
        versions = versions.dropLast(1)
        revisionError = null
    }

    fun edit(next: ScreenEvent?) {
        if (event == null || busy || revising || result != null) return
        if (next == null) {
            error = CalendarProblem.LOCAL_TIME
            return
        }
        event = next
        error = next.problem(System.currentTimeMillis())
    }

    fun reset() {
        if (busy || revising || result != null) return
        edit(original)
        versions = emptyList()
        type("")
    }

    var busy by mutableStateOf(false)
        private set
    var targets by mutableStateOf<List<CalendarTarget>>(emptyList())
        private set
    var result by mutableStateOf<CalendarResult?>(null)
        private set
    var fallback by mutableStateOf(false)
        private set

    fun begin(context: Context, proposed: ScreenEvent) {
        if (event != null) return
        original = proposed
        event = proposed
        error = proposed.problem(System.currentTimeMillis())
        if (CalendarTool.granted(context)) load(context)
    }

    fun close() {
        if (busy || revising) return
        versions = emptyList()
        instruction = ""
        revisionError = null
        original = null
        event = null
        error = null
        targets = emptyList()
        result = null
        fallback = false
    }

    fun load(context: Context) {
        if (busy || revising || event == null || result != null) return
        val tool = CalendarTool(context.contentResolver)
        busy = true
        viewModelScope.launch {
            try {
                targets = withContext(Dispatchers.IO) { tool.targets() }
                fallback = targets.isEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fallback = true
            } finally {
                busy = false
            }
        }
    }

    fun execute(context: Context, target: CalendarTarget? = null) {
        val current = event ?: return
        val proposal = current.copy(title = current.title.trim(), location = current.location.trim())
        if (busy || revising || instruction.isNotBlank() || !CalendarTool.granted(context)) return
        val created = result as? CalendarResult.Created ?: (result as? CalendarResult.Incomplete)?.created
        if (target == null && created == null) return
        if (target != null && (target !in targets || result != null)) return
        if (target != null) {
            error = proposal.problem(System.currentTimeMillis())
            if (error != null) return
            event = proposal
        }
        val tool = CalendarTool(context.contentResolver)
        busy = true
        viewModelScope.launch {
            try {
                result = withContext(Dispatchers.IO) {
                    if (created != null) tool.undo(created)
                    else tool.create(CalendarEntry(requireNotNull(target), proposal))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                result = CalendarResult.Unverified
            } finally {
                busy = false
            }
        }
    }
}

@Composable
internal fun CalendarTaskPanel(
    task: CalendarTask,
    provider: () -> OpenAiLlmProvider?,
    revised: (String, String) -> Unit,
    finish: (String, ToolStatus, ScreenEvent) -> Unit,
) {
    val event = task.event ?: return
    val context = LocalContext.current
    val grant = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        task.load(context)
    }
    val status = when (task.result) {
        is CalendarResult.Created -> if (event.reminderMinutes == null) R.string.event_created else R.string.calendar_verified
        is CalendarResult.Incomplete -> R.string.calendar_incomplete
        CalendarResult.Removed -> R.string.event_removed
        CalendarResult.Unverified -> R.string.event_unknown
        CalendarResult.Duplicate -> R.string.event_duplicate
        null -> R.string.event_plan
    }
    val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
    val start = format.format(Instant.ofEpochMilli(event.start))
    val end = format.format(Instant.ofEpochMilli(event.endMillis))
    val reminder = when (val minutes = event.reminderMinutes) {
        null -> ""
        0 -> stringResource(R.string.calendar_at_start)
        else -> stringResource(R.string.calendar_before, minutes)
    }
    fun close() {
        if (task.revising) {
            task.stopRevision()
            return
        }
        if (task.busy) return
        val outcome = when (task.result) {
            null -> ToolStatus.DECLINED
            is CalendarResult.Created -> ToolStatus.SUCCEEDED
            CalendarResult.Removed -> ToolStatus.CANCELLED
            else -> ToolStatus.FAILED
        }
        val message = context.getString(if (task.result == null) R.string.calendar_cancelled else status)
        val details = listOf(message, event.title, "$start – $end", event.location, reminder)
        finish(details.filter { it.isNotBlank() }.joinToString("\n"), outcome, event)
        task.close()
    }
    AgentPanel(stringResource(status), ::close, footer = {
        if (task.result == null && !task.busy) {
            val focus = LocalFocusManager.current
            task.revisionError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            if (task.revising) Text(stringResource(R.string.revise_work))
            else if (task.versions.isNotEmpty() && task.instruction.isBlank()) {
                TextButton(onClick = task::undoRevision) {
                    Text(stringResource(R.string.revise_undo, task.versions.last().first.take(26)), maxLines = 1)
                }
            }
            TaskComposer(
                taskId = "calendar", text = task.instruction, enabled = !task.revising,
                canRun = task.instruction.isNotBlank() && task.instruction.length <= 400 && !task.revising,
                running = task.revising, compact = true, editor = remember { FocusRequester() },
                attachment = {}, onOpenQuickTasks = null, onTextChange = task::type,
                onStop = task::stopRevision, resending = false, hint = R.string.revise_hint,
                onRun = {
                    focus.clearFocus()
                    task.revise(provider()) { request, updated ->
                        val whenText = format.format(Instant.ofEpochMilli(updated.start)) + " – " +
                            format.format(Instant.ofEpochMilli(updated.endMillis))
                        val alert = when (val minutes = updated.reminderMinutes) {
                            null -> context.getString(R.string.edit_event_none)
                            0 -> context.getString(R.string.calendar_at_start)
                            else -> context.getString(R.string.calendar_before, minutes)
                        }
                        val details = listOf(updated.title, whenText, updated.location, alert)
                        revised(request, details.filter(String::isNotBlank).joinToString("\n"))
                    }
                },
            )
        }
    }) {
        if (task.result == null && !task.busy && !task.revising) {
            CalendarEditor(task, event)
        } else {
            Text(event.title)
            Text("$start – $end")
            if (event.location.isNotBlank()) Text(event.location)
            if (reminder.isNotEmpty()) Text(reminder)
        }
        when {
            task.revising -> Unit
            task.busy -> Text(stringResource(R.string.event_work))
            task.result is CalendarResult.Created || task.result is CalendarResult.Incomplete -> SettingsGroup {
                SettingsItem(stringResource(R.string.event_undo), { task.execute(context) })
            }
            task.result != null -> Unit
            task.fallback -> {
                Text(stringResource(R.string.event_fallback))
                SettingsGroup {
                    SettingsItem(stringResource(R.string.screen_editor), enabled = task.canConfirm, onClick = {
                        if (context.editEvent(event)) close()
                        else Toast.makeText(context, R.string.screen_no_calendar, Toast.LENGTH_SHORT).show()
                    })
                }
            }
            task.targets.isEmpty() -> SettingsGroup {
                SettingsItem(stringResource(R.string.event_grant), { grant.launch(CalendarTool.permissions) })
            }
            else -> SettingsGroup {
                task.targets.forEach { calendar ->
                    SettingsItem(
                        title = stringResource(R.string.event_add, calendar.name),
                        description = stringResource(if (calendar.local) R.string.event_local else R.string.event_sync),
                        enabled = task.canConfirm,
                        onClick = { task.execute(context, calendar) },
                    )
                }
            }
        }
    }
}
