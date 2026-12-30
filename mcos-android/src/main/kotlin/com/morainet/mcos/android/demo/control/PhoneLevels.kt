package com.morainet.mcos.android.demo.control

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.sync.Mutex

internal data class PhoneLevel(val brightness: Boolean, val value: Int, val max: Int, val auto: Boolean = false) {
    val percent get() = (value * 100.0 / max).roundToInt()

    fun target(command: PhoneCommand): PhoneLevel? {
        val minimum = if (brightness) 5 else 0
        val next = when (command) {
            is PhoneCommand.Level -> {
                if (brightness != command.brightness || command.percent !in minimum..100) return null
                (max * (command.percent / 100.0)).roundToInt()
            }
            is PhoneCommand.Adjust -> {
                val limit = if (brightness) 100 else 10
                if (brightness != command.brightness || command.delta !in -limit..limit || command.delta == 0) return null
                val step = if (brightness) (max * (abs(command.delta) / 100.0)).roundToInt() else abs(command.delta)
                val floor = (max * minimum / 100.0).roundToInt()
                val bounded = (value + if (command.delta > 0) step else -step).coerceIn(floor, max)
                // A decrease from below the manual floor must never brighten the display.
                if (bounded == value || (bounded > value) != (command.delta > 0)) return this
                bounded
            }
            else -> return null
        }
        return copy(value = next, auto = false)
    }
}

internal class LevelChange(val before: PhoneLevel, val after: PhoneLevel, private val at: Long) {
    fun canRestore(current: PhoneLevel, now: Long) = now - at in 0L..300_000L && current == after
}

// Both the Runtime and the local assistant create short-lived engines. Keep one process-local
// undo entry, bound by identity to the confirmation that the user actually saw.
internal object PhoneChanges {
    val mutex = Mutex()
    @Volatile var last: LevelChange? = null
}
