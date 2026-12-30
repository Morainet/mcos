package com.morainet.mcos.android.demo.screen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.provider.CalendarContract.Events

internal fun Context.editEvent(event: ScreenEvent): Boolean {
    val variants = listOf(
        Intent(Intent.ACTION_INSERT).setDataAndType(Events.CONTENT_URI, "vnd.android.cursor.dir/event"),
        Intent(Intent.ACTION_INSERT, Events.CONTENT_URI),
        Intent(Intent.ACTION_INSERT).setType("vnd.android.cursor.dir/event"),
        Intent(Intent.ACTION_EDIT).setType("vnd.android.cursor.item/event"),
    )
    for (intent in variants) {
        intent.putExtra(Events.TITLE, event.title)
            .putExtra(Events.EVENT_LOCATION, event.location)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.start)
        event.end?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
        try {
            startActivity(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            continue
        } catch (_: SecurityException) {
            continue
        }
    }
    return false
}
