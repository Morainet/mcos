package com.morainet.mcos.android.demo.control

/** Parse only complete, explicit user requests. Never parse model output or screen text. */
internal sealed interface PhoneCommand {
    data class Level(val brightness: Boolean, val percent: Int) : PhoneCommand
    /** Native media steps, or percentage points for display brightness. */
    data class Adjust(val brightness: Boolean, val delta: Int) : PhoneCommand
    data class Undo(val change: LevelChange?) : PhoneCommand
    data class Open(val label: String) : PhoneCommand
    data object InvalidLevel : PhoneCommand

    companion object {
        private val level = Regex(
            "(?:把|将)?((?:媒体)?音量|(?:屏幕)?亮度)(?:设置为|设为|调到|调至|调整为|设置成|调成|设置到)" +
                "(?:百分之([0-9]{1,3}|一百|[一二三四五六七八九]?十[一二三四五六七八九]?|[零一二三四五六七八九])|([0-9]{1,3})[%％])",
        )
        private val adjust = Regex(
            "(?:把|将)?(?:再)?((?:媒体)?音量|声音|(?:屏幕)?亮度|屏幕)?(?:再)?" +
                "(调高|调低|增大|减小|提高|降低|增加|减少|调大|调小|大声|小声|调亮|调暗|亮|暗|大|小)" +
                "(一点点|一点|点儿?|一档|([1-9][0-9]?)档|(?:百分之([0-9]{1,3}|一百|[一二三四五六七八九]?十[一二三四五六七八九]?|[零一二三四五六七八九])|([0-9]{1,3})[%％]))",
        )
        private val undo = Regex("撤销(?:刚才|上一次|上次)(?:的)?(?:手机操作|调节|调整)")
        private val open = Regex("(?:打开|启动)([\\p{L}0-9][\\p{L}0-9 ._-]{0,29})")
        private fun percentage(raw: String): Int {
            raw.toIntOrNull()?.let { return it }
            if (raw == "一百") return 100
            val digits = "零一二三四五六七八九"
            if ('十' !in raw) return digits.indexOf(raw)
            val tens = raw.substringBefore('十').ifEmpty { "一" }
            val units = raw.substringAfter('十').ifEmpty { "零" }
            return digits.indexOf(tens) * 10 + digits.indexOf(units)
        }

        fun local(input: String, modelAvailable: Boolean): PhoneCommand? =
            parse(input)?.takeIf { !modelAvailable || it !is Open }

        fun parse(input: String): PhoneCommand? {
            if (input.length > 128) return null
            val cleaned = input.trim().removeSuffix("。").replaceFirst(Regex("^(?:请)?(?:帮我|给我)?"), "")
            val text = if (cleaned.any { it in 'A'..'Z' || it in 'a'..'z' }) cleaned else cleaned.replace(" ", "")
            level.matchEntire(text)?.let {
                val value = percentage(it.groupValues[2] + it.groupValues[3])
                val brightness = it.groupValues[1].endsWith("亮度")
                if (value > 100 || (brightness && value < 5)) return InvalidLevel
                return Level(brightness, value)
            }
            if (undo.matches(text)) return Undo(PhoneChanges.last)
            adjust.matchEntire(text)?.groupValues?.let { parts ->
                val subject = parts[1]
                val verb = parts[2]
                val light = verb.endsWith("亮") || verb.endsWith("暗")
                val sound = verb.endsWith("声") || verb in listOf("大", "小", "调大", "调小")
                if (subject.isEmpty() && !light && !verb.endsWith("声")) return null
                val brightness = subject.endsWith("亮度") || subject == "屏幕" || (subject.isEmpty() && light)
                if ((brightness && sound) || (!brightness && light)) return null
                val increase = verb in listOf("调高", "增大", "提高", "增加", "调大", "大声", "调亮", "亮", "大")
                val amount = when {
                    parts[3].endsWith("档") -> if (brightness) return null else parts[4].toIntOrNull() ?: 1
                    parts[5].isNotEmpty() || parts[6].isNotEmpty() ->
                        if (brightness) percentage(parts[5] + parts[6]) else return null
                    brightness -> 10
                    else -> 1
                }
                if (amount !in 1..(if (brightness) 100 else 10)) return InvalidLevel
                return Adjust(brightness, if (increase) amount else -amount)
            }
            val name = open.matchEntire(text)?.groupValues?.get(1) ?: return null
            if (listOf("然后", "并且", "再点击", "并发送").any { it in name }) return null
            return Open(name)
        }
    }
}
