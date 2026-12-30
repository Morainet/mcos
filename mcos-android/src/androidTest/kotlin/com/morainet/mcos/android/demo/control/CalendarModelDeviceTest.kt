package com.morainet.mcos.android.demo.control

import android.content.Intent
import android.provider.CalendarContract.Events
import androidx.lifecycle.ViewModelProvider
import com.morainet.mcos.android.demo.MainActivity
import com.morainet.mcos.android.demo.shell.McosViewModel
import android.provider.CalendarContract.Reminders
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.morainet.mcos.android.demo.screen.CalendarTask
import com.morainet.mcos.android.host.AndroidLlmHttpTransport
import com.morainet.mcos.llm.LlmConfig
import com.morainet.mcos.llm.OpenAiLlmProvider
import com.morainet.mcos.llm.LlmStreamFrame
import com.morainet.mcos.llm.StreamingLlmHttpTransport
import java.io.File
import java.time.Instant
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Two separate opt-ins: real localhost model, then temporary calendar write and cleanup. */
class CalendarModelDeviceTest {
    @Test fun realModelPlansTomorrowWithAlert(): Unit = runBlocking {
        val options = InstrumentationRegistry.getArguments()
        val model = options.getString("localCalendarModel")
        assumeTrue(!model.isNullOrBlank())
        val exchange = options.getString("localExchange")
        val multi = options.getString("multiTurn") == "true"
        var round = 0
        val transport = AndroidLlmHttpTransport()
        val provider = OpenAiLlmProvider(
            config = LlmConfig(
                apiKey = "local", model = requireNotNull(model),
                endpoint = "http://127.0.0.1:21468/v1/chat/completions",
            ),
            // Optional loopback relay for USB links that reset during inference. The host forwards
            // this synthetic request to Ollama and copies its unmodified SSE response back.
            transport = if (exchange == null) transport else object : StreamingLlmHttpTransport by transport {
                override fun postEvents(
                    url: String, apiKey: String, body: String, connectTimeoutMs: Long, requestTimeoutMs: Long,
                ) = flow {
                    require(exchange.matches(Regex("[0-9]{10,16}")))
                    val dir = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
                    val key = if (multi) "$exchange-${++round}" else exchange
                    val request = File(dir, "calendar-$key.request")
                    val response = File(dir, "calendar-$key.response")
                    check(!request.exists() && !response.exists())
                    try {
                        request.writeText(body)
                        withTimeout(180_000L) { while (!response.exists()) delay(250) }
                        for (line in response.readLines()) {
                            if (line.startsWith("data: ")) emit(LlmStreamFrame.Data(line.substring(6)))
                        }
                    } finally {
                        request.delete()
                        response.delete()
                    }
                }
            },
        )
        val goal = if (multi) "帮我安排明天下午三点的「MCOS测试项目例会」"
        else "帮我安排明天下午三点的「MCOS测试项目例会」，提前半小时提醒我"
        assertTrue(CalendarPlanner.accepts(goal))
        val zone = ZoneId.systemDefault()
        val tomorrow = LocalDate.now(zone).plusDays(1)
        val initial = requireNotNull(CalendarPlanner.propose(provider, goal, null))
        val first = Instant.ofEpochMilli(initial.start).atZone(zone)
        Log.i(TAG, "Qwen3: ${initial.title}, $first, lead=${initial.reminderMinutes} min")
        assertEquals(tomorrow.atTime(15, 0).atZone(zone), first)
        assertEquals(if (multi) null else 30, initial.reminderMinutes)
        assertTrue(initial.title.contains("例会"))
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = app.contentResolver
        val review = options.getString("reviewMs")?.toLongOrNull()?.coerceIn(0, 45_000) ?: 0
        val activity = if (review > 0) InstrumentationRegistry.getInstrumentation().startActivitySync(
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        ) as MainActivity else null
        withContext(Dispatchers.Main) {
            val task = activity?.let {
                val models = ViewModelProvider(it)
                val vm = models[McosViewModel::class.java]
                withTimeout(15_000L) { while (!vm.uiState.value.tasksReady) delay(25) }
                vm.newTask()
                models[CalendarTask::class.java]
            } ?: CalendarTask()
            suspend fun settle() = withTimeout(90_000) { while (task.busy || task.revising) delay(25) }
            task.begin(app, initial)
            settle()
            if (multi) {
                val duration = 45 * 60_000L
                task.edit(initial.copy(end = initial.start + duration))
                suspend fun revise(request: String) {
                    task.type(request)
                    task.revise(provider) { _, changed ->
                        val local = Instant.ofEpochMilli(changed.start).atZone(zone)
                        Log.i(TAG, "Qwen3: $request -> $local, ${changed.location}, lead=${changed.reminderMinutes}")
                    }
                    settle()
                    assertNull(task.revisionError)
                }
                revise("改到下午四点，地点放在公司会议室")
                val second = requireNotNull(task.event)
                assertEquals(tomorrow.atTime(16, 0).atZone(zone).toInstant().toEpochMilli(), second.start)
                assertEquals("公司会议室", second.location)
                assertEquals(initial.title, second.title)
                assertEquals(second.start + duration, second.end)
                assertNull(second.reminderMinutes)
                revise("再提前十五分钟提醒我")
                assertEquals(second.copy(reminderMinutes = 15), task.event)
                assertEquals(2, task.versions.size)
                Log.i(TAG, "Verified same draft, 45-minute manual duration and two revisions")
            }
            val plan = requireNotNull(task.event)
            val start = Instant.ofEpochMilli(plan.start).atZone(zone)
            val minutes = requireNotNull(plan.reminderMinutes)
            delay(review)
            if (options.getString("temporaryCalendarTest") != "true") {
                task.close()
                activity?.finish()
                return@withContext
            }
            check(task.event == plan)
            val target = task.targets.first()
            fun rows(): List<Long> = checkNotNull(resolver.query(
                Events.CONTENT_URI, arrayOf(Events._ID),
                "calendar_id=? AND title=? AND dtstart=? AND deleted=0",
                arrayOf(target.id.toString(), plan.title, plan.start.toString()), null,
            )).use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getLong(0)) } }
            fun alertCount(id: Long) = checkNotNull(resolver.query(
                Reminders.CONTENT_URI, arrayOf(Reminders._ID),
                "event_id=? AND minutes=? AND method=?",
                arrayOf(id.toString(), minutes.toString(), Reminders.METHOD_ALERT.toString()), null,
            )).use { it.count }
            check(rows().isEmpty()) { "Matching event already present. Nothing changed." }
            try {
                task.execute(app, target)
                settle()
                assertTrue(task.result is CalendarResult.Created)
                val id = rows().single()
                assertEquals(1, alertCount(id))
                Log.i(TAG, "Verified event=1 alert=1 at ${start.minusMinutes(minutes.toLong())}")
            } finally {
                withContext(NonCancellable) {
                    settle()
                    val created = rows().singleOrNull()
                    if (created != null) {
                        if (task.result is CalendarResult.Created || task.result is CalendarResult.Incomplete) {
                            task.execute(app)
                            settle()
                        }
                        if (created in rows()) CalendarTool(resolver).undo(
                            CalendarResult.Created(created, CalendarEntry(target, plan)),
                        )
                        assertTrue(rows().isEmpty())
                        assertEquals(0, alertCount(created))
                        Log.i(TAG, "Verified cleanup: event=0 alert=0")
                    }
                    task.close()
                    activity?.finish()
                }
            }
        }
    }

    private companion object {
        const val TAG = "McosCalendarTest"
    }
}
