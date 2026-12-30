package com.morainet.mcos.android.demo.control

/** Parse only complete, explicit user requests. Never parse model output or screen text. */
internal sealed interface PhoneCommand {
    data class Level(val brightness: Boolean, val percent: Int) : PhoneCommand
    data class Open(val label: String) : PhoneCommand
    data object InvalidLevel : PhoneCommand

    companion object {
        private val level = Regex(
            "(?:把|将)?((?:媒体)?音量|(?:屏幕)?亮度)(?:设置为|设为|调到|调至|调整为|设置成|调成|设置到)" +
                "(?:百分之([0-9]{1,3}|一百|[一二三四五六七八九]?十[一二三四五六七八九]?|[零一二三四五六七八九])|([0-9]{1,3})[%％])",
        )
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
            val name = open.matchEntire(text)?.groupValues?.get(1) ?: return null
            if (listOf("然后", "并且", "再点击", "并发送").any { it in name }) return null
            return Open(name)
        }
    }
}
