package com.morainet.mcos.android.demo.screen

import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.morainet.mcos.android.demo.MainActivity
import com.morainet.mcos.android.demo.control.CalendarResult
import com.morainet.mcos.android.demo.control.CalendarTool
import com.morainet.mcos.android.demo.shell.McosViewModel
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class CalendarEditDeviceTest {
    @Test fun editsReachCalendarAndUndo(): Unit = runBlocking {
        val options = InstrumentationRegistry.getArguments()
        assumeTrue(options.getString("temporaryCalendarTest") == "true")
        val instrument = InstrumentationRegistry.getInstrumentation()
        val context = instrument.targetContext
        check(CalendarTool.granted(context))
        val zone = ZoneId.systemDefault()
        val day = LocalDate.now(zone).plusDays(1)
        val initial = ScreenEvent(
            "MCOS 测试例会", "", day.atTime(15, 0).atZone(zone).toInstant().toEpochMilli(), null, 30,
        )
        val activity = instrument.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        ) as MainActivity
        withContext(Dispatchers.Main) {
            val models = ViewModelProvider(activity)
            val vm = models[McosViewModel::class.java]
            val task = models[CalendarTask::class.java]
            suspend fun settle() = withTimeout(15_000L) { while (task.busy) delay(30) }
            try {
                withTimeout(15_000L) { while (!vm.uiState.value.tasksReady) delay(30) }
                vm.newTask()
                task.begin(context, initial)
                settle()
                val target = task.targets.first()
                task.edit(initial.copy(title = " "))
                task.execute(context, target)
                assertEquals(CalendarProblem.TITLE, task.error)
                assertNull(task.result)
                task.reset()
                assertEquals(initial, task.event)
                val moved = requireNotNull(initial.reschedule(true, day.atTime(16, 0), zone))
                val revised = requireNotNull(moved.reschedule(false, day.atTime(16, 45), zone))
                    .copy(title = "MCOS 测试 · 项目例会", location = "湖畔书屋 302 室", reminderMinutes = 15)
                task.edit(revised)
                assertNull(task.error)
                delay(options.getString("reviewMs")?.toLongOrNull()?.coerceIn(0, 45_000) ?: 1000)
                check(task.event == revised)
                task.execute(context, target)
                settle()
                val saved = task.result as CalendarResult.Created
                assertEquals(revised, saved.entry.event)
                Log.i("McosCalendarEdit", "Verified: $day 16:00-16:45, title, venue and 15-minute alert")
                task.edit(initial)
                assertEquals(revised, task.event)
            } finally {
                withContext(NonCancellable) {
                    settle()
                    if (task.result is CalendarResult.Created || task.result is CalendarResult.Incomplete) {
                        task.execute(context)
                        settle()
                        assertEquals(CalendarResult.Removed, task.result)
                        Log.i("McosCalendarEdit", "Verified cleanup: event=0 alert=0")
                    }
                    task.close()
                    activity.finish()
                }
            }
        }
    }
}
