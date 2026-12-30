package com.morainet.mcos.android.demo.screen

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.morainet.mcos.android.demo.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun CalendarEditor(task: CalendarTask, event: ScreenEvent) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val zone = ZoneId.systemDefault()
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceVariant.copy(alpha = .45f)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            CalendarField(event.title, stringResource(R.string.edit_event_title), true) {
                task.edit(event.copy(title = it))
            }
            CalendarField(event.location, stringResource(R.string.edit_event_place), false) {
                task.edit(event.copy(location = it))
            }
        }
    }
    Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceVariant.copy(alpha = .45f)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)) {
            for (start in listOf(true, false)) {
                val label = stringResource(if (start) R.string.edit_event_start else R.string.edit_event_end)
                val time = Instant.ofEpochMilli(if (start) event.start else event.endMillis)
                DateTimeRow(label, time.atZone(zone).toLocalDateTime()) {
                    task.edit(event.reschedule(start, it, zone))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.edit_event_alarm), Modifier.weight(1f))
                Box {
                    var open by remember { mutableStateOf(false) }
                    TextButton(onClick = { focus.clearFocus(); open = true }) {
                        Text(alertLabel(event.reminderMinutes))
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        val options = listOf(null, 0, 5, 10, 15, 30, 60, 120, 1440, event.reminderMinutes)
                        options.distinct().sortedBy { it ?: -1 }.forEach { minutes ->
                            DropdownMenuItem(
                                text = { Text(alertLabel(minutes)) },
                                onClick = {
                                    task.edit(event.copy(reminderMinutes = minutes))
                                    open = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    val problem = task.error
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        val hint = when (problem) {
            CalendarProblem.TITLE -> R.string.edit_event_missing
            CalendarProblem.RANGE -> R.string.edit_event_range
            CalendarProblem.START -> R.string.edit_event_past
            CalendarProblem.REMINDER -> R.string.edit_event_late
            CalendarProblem.LOCAL_TIME -> R.string.edit_event_ambiguous
            null -> if (event.end == null) R.string.event_duration else R.string.edit_event_confirm
        }
        Text(
            stringResource(hint), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = if (problem == null) colors.onSurfaceVariant else colors.error,
        )
        if (task.modified || problem != null) {
            TextButton(onClick = { focus.clearFocus(); task.reset() }) {
                Text(stringResource(R.string.edit_event_reset))
            }
        }
    }
}

@Composable
private fun alertLabel(minutes: Int?) = when (minutes) {
    null -> stringResource(R.string.edit_event_none)
    0 -> stringResource(R.string.calendar_at_start)
    1440 -> stringResource(R.string.edit_event_day)
    else -> stringResource(R.string.calendar_before, minutes)
}

@Composable
private fun CalendarField(value: String, hint: String, title: Boolean, change: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val style = if (title) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    BasicTextField(
        value = value,
        onValueChange = { if (it.length <= 180 && it.none(Char::isISOControl)) change(it) },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint }.padding(vertical = 12.dp),
        singleLine = true,
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(hint, style = style, color = colors.onSurfaceVariant)
                field()
            }
        },
    )
}

@Composable
private fun DateTimeRow(label: String, value: LocalDateTime, change: (LocalDateTime) -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var pickDate by remember { mutableStateOf<Boolean?>(null) }
    val use24 = DateFormat.is24HourFormat(context)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, Modifier.weight(1f))
        TextButton(onClick = { focus.clearFocus(); pickDate = true }) {
            Text(value.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
        }
        TextButton(onClick = { focus.clearFocus(); pickDate = false }) {
            Text(value.format(DateTimeFormatter.ofPattern(if (use24) "HH:mm" else "h:mm a")))
        }
    }
    pickDate?.let { date ->
        DisposableEffect(date, value, context) {
            val picker = if (date) {
                DatePickerDialog(context, { _, year, month, day ->
                    change(LocalDate.of(year, month + 1, day).atTime(value.toLocalTime()))
                }, value.year, value.monthValue - 1, value.dayOfMonth)
            } else {
                TimePickerDialog(context, { _, hour, minute ->
                    change(value.withHour(hour).withMinute(minute))
                }, value.hour, value.minute, use24)
            }
            picker.setOnDismissListener { pickDate = null }
            picker.show()
            onDispose { picker.dismiss() }
        }
    }
}
