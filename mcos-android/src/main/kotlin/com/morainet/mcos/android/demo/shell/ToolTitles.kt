package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.R

internal fun ToolCall.titleResource(): Int = when (commandId) {
    "calendar.create" -> R.string.calendar_tool
    "calendar.reminder" -> R.string.calendar_reminder
    "phone.open" -> R.string.control_open
    "phone.volume", "phone.adjust_volume" -> R.string.tool_volume
    "phone.brightness", "phone.adjust_brightness" -> R.string.tool_brightness
    "record.latest_completed" -> R.string.tools_find_record
    "record.export" -> R.string.tools_export
    "adb.inspect_mcos" -> R.string.tools_inspect
    "" -> R.string.tools_batch
    "sys.device.battery" -> R.string.tool_battery
    "sys.device.volume" -> R.string.tool_volume
    "sys.device.wifi" -> R.string.tool_wifi
    "sys.device.screen" -> R.string.tool_screen
    "sys.device.location" -> R.string.tool_location
    "sys.device.brightness" -> R.string.tool_brightness
    "file.list" -> R.string.tool_list
    "file.search" -> R.string.tool_search
    "file.stat" -> R.string.tool_stat
    "file.read", "file.read_granted" -> R.string.tool_read
    "file.write" -> R.string.tool_write
    "file.delete" -> R.string.tool_delete
    "file.pick" -> R.string.tool_pick
    "photo.search" -> R.string.tool_photos
    "photo.compress" -> R.string.tool_compress
    "camera.capture" -> R.string.tool_camera
    "camera.scan" -> R.string.tool_scan
    "sys.notify" -> R.string.tool_notify
    "sys.share" -> R.string.tool_share
    "sys.clipboard" -> R.string.tool_clipboard
    "sys.openUrl" -> R.string.tool_url
    "sys.intent.start" -> R.string.tool_intent
    "sys.vibrate" -> R.string.tool_vibrate
    "sys.event.emit" -> R.string.tool_event
    "hello.world" -> R.string.tool_hello
    else -> R.string.tool_other
}
