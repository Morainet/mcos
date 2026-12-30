package com.morainet.mcos.android.demo.control

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import com.morainet.mcos.android.demo.screen.ScreenEvent
import com.morainet.mcos.android.demo.screen.endMillis
import com.morainet.mcos.android.demo.screen.problem
import java.time.ZoneId

internal data class CalendarTarget(val id: Long, val name: String, val local: Boolean)
internal data class CalendarEntry(val target: CalendarTarget, val event: ScreenEvent) {
    val end = event.endMillis
}

internal sealed interface CalendarResult {
    data class Created(val id: Long, val entry: CalendarEntry) : CalendarResult
    data class Incomplete(val created: Created) : CalendarResult
    data object Duplicate : CalendarResult
    data object Removed : CalendarResult
    data object Unverified : CalendarResult
}

/** No general event listing. Only check the confirmed event and the row URI returned by insert. */
internal class CalendarTool(private val resolver: ContentResolver) {
    companion object {
        val permissions = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

        fun granted(context: Context) = permissions.all {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun targets(): List<CalendarTarget> {
        val fields = arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_TYPE)
        return checkNotNull(resolver.query(
            Calendars.CONTENT_URI, fields,
            "${Calendars.VISIBLE}=1 AND ${Calendars.CALENDAR_ACCESS_LEVEL}>=?",
            arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString()), null,
        )).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val local = cursor.getString(2) == CalendarContract.ACCOUNT_TYPE_LOCAL
                    add(CalendarTarget(cursor.getLong(0), cursor.getString(1).orEmpty(), local))
                }
            }.sortedByDescending { it.local }
        }
    }

    private fun find(entry: CalendarEntry, id: Long? = null): Boolean {
        val conditions = mutableListOf("calendar_id=?", "title=?", "dtstart=?", "deleted=0")
        val args = mutableListOf(entry.target.id.toString(), entry.event.title, entry.event.start.toString())
        if (id != null) {
            conditions += listOf("_id=?", "dtend=?", "(eventLocation=? OR (eventLocation IS NULL AND ?=''))")
            args += listOf(id.toString(), entry.end.toString(), entry.event.location, entry.event.location)
        }
        return checkNotNull(resolver.query(
            Events.CONTENT_URI, arrayOf(Events._ID), conditions.joinToString(" AND "), args.toTypedArray(), null,
        )).use { it.moveToFirst() }
    }

    private fun alertExists(id: Long, minutes: Int): Boolean = checkNotNull(resolver.query(
        Reminders.CONTENT_URI, arrayOf(Reminders._ID),
        "event_id=? AND minutes=? AND method=?",
        arrayOf(id.toString(), minutes.toString(), Reminders.METHOD_ALERT.toString()), null,
    )).use { it.moveToFirst() }

    fun create(entry: CalendarEntry): CalendarResult {
        check(entry.event.problem(System.currentTimeMillis()) == null)
        check(entry.target in targets())
        if (find(entry)) return CalendarResult.Duplicate
        val values = ContentValues().apply {
            put(Events.CALENDAR_ID, entry.target.id)
            put(Events.TITLE, entry.event.title)
            put(Events.EVENT_LOCATION, entry.event.location)
            put(Events.DTSTART, entry.event.start)
            put(Events.DTEND, entry.end)
            put(Events.EVENT_TIMEZONE, ZoneId.systemDefault().id)
        }
        val minutes = entry.event.reminderMinutes
        val operations = arrayListOf(ContentProviderOperation.newInsert(Events.CONTENT_URI).withValues(values).build())
        if (minutes != null) {
            check(entry.event.start - minutes * 60_000L > System.currentTimeMillis())
            operations += ContentProviderOperation.newInsert(Reminders.CONTENT_URI)
                .withValueBackReference(Reminders.EVENT_ID, 0)
                .withValue(Reminders.MINUTES, minutes)
                .withValue(Reminders.METHOD, Reminders.METHOD_ALERT)
                .build()
        }
        val uri = resolver.applyBatch(CalendarContract.AUTHORITY, operations).first().uri
            ?: return CalendarResult.Unverified
        val id = ContentUris.parseId(uri)
        if (!find(entry, id)) return CalendarResult.Unverified
        val created = CalendarResult.Created(id, entry)
        if (minutes != null && !runCatching { alertExists(id, minutes) }.getOrDefault(false)) {
            return CalendarResult.Incomplete(created)
        }
        return created
    }

    fun undo(created: CalendarResult.Created): CalendarResult {
        val (id, entry) = created
        check(find(entry, id))
        val count = resolver.delete(ContentUris.withAppendedId(Events.CONTENT_URI, id), null, null)
        val removed = count == 1 && !find(entry) &&
            entry.event.reminderMinutes?.let { !alertExists(id, it) } != false
        return if (removed) CalendarResult.Removed else CalendarResult.Unverified
    }
}
