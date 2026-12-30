package com.morainet.mcos.android.demo.screen

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Accept unambiguous model formatting variations without silently changing the event's wall clock. */
internal object ModelDateTime {
    private val dateTime = Regex(
        """([0-9]{4})-([0-9]{1,2})-([0-9]{1,2})[Tt ]+([0-9]{1,2}):([0-9]{2})""" +
            """(?::00(?:[.]0{1,9})?)?(Z|[+-][0-9]{2}:?[0-9]{2})?""",
    )
    private val repeatedSeparator = Regex("""(?<=[0-9])--(?=[0-9])""")
    private val slashDate = Regex("""^([0-9]{4})/([0-9]{1,2})/([0-9]{1,2})""")
    private val chineseDate = Regex("""^([0-9]{4})年\s*([0-9]{1,2})月\s*([0-9]{1,2})日\s*""")

    fun millis(raw: String, zone: ZoneId): Long {
        val normalized = raw.trim()
            .replace('：', ':')
            .replace(repeatedSeparator, "-")
            .replace(slashDate, "$1-$2-$3")
            .replace(chineseDate, "$1-$2-$3 ")
        val parts = requireNotNull(dateTime.matchEntire(normalized)).groupValues
        val local = LocalDateTime.of(
            parts[1].toInt(), parts[2].toInt(), parts[3].toInt(), parts[4].toInt(), parts[5].toInt(),
        )
        require(local.year in 1970..2100)
        val offsets = zone.rules.getValidOffsets(local)
        val offset = if (parts[6].isBlank()) offsets.single()
        else ZoneOffset.of(parts[6]).also { require(it in offsets) }
        return local.toInstant(offset).toEpochMilli()
    }
}
