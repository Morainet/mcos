package com.morainet.mcos.android.demo.shell

import com.morainet.mcos.android.demo.control.PhoneCommand
import com.morainet.mcos.android.demo.control.PhoneTool
import com.morainet.mcos.llm.LlmPlanner

/**
 * Select tools for self-contained requests. Only the Agent may dispatch reads through Runtime.
 * Unrecognized words in a device request keep the full planner available.
 */
internal object ConversationTools {
    // Only these local measurements accept empty arguments and support direct dispatch.
    val directReads = setOf("sys.device.battery", "sys.device.screen", "sys.device.volume")

    private val readings = mapOf(
        "sys.device.battery" to Regex("电池(?:温度|状态|电量)?|电量|(?<=多少)电|充电(?:状态|情况)?|battery|charging"),
        "sys.device.screen" to Regex("屏幕(?:分辨率|尺寸|信息|亮度|方向|密度)|分辨率|screen (?:resolution|brightness)"),
        "sys.device.volume" to Regex("媒体音量|铃声音量|闹钟音量|音量|(?:media |ring |alarm )?volume"),
        "record.latest_completed" to Regex("巡检记录|巡检编号|inspection record"),
    )
    private val query = Regex("查|看|读|显示|告诉我|获取|检测|检查|多少|几度|剩|当前|现在|状态|最近|最新|check|show|read|what")
    private val fillers = Regex(
        "帮我|给我|请|查询|查一下|查看|查查|查|看一下|看看|看|读取|获取|检查|检测|显示|告诉我|" +
            "这台|这部|我的|本机|手机|设备|现在|当前|最近|最新|已完成|完成|工具|使用|调用|只读|别改设置|不要修改设置|" +
            "还有|还剩|剩余|剩|多少|几度|如何|怎么样|情况|状态|是否|正在|一次|一下|的|是|在|以及|和|与|用|了|吗|呢|同时|分别|and|" +
            "please|check|show|read|what|is|the|my|this|device|phone|current|level|status|temperature|me|" +
            "[\\s，,。.!！?？、]",
    )
    private val presentation = Regex(
        "(?:请)?(?:用|以|按)?(?:表格|列表|中文|markdown|一句话|两句话|三句话|简短|简要|直接)" +
            "(?:列出|展示|回答|说明|总结|解释|整理|给出|呈现|输出)?.*",
    )
    private val action = Regex(
        "打开|关闭|导出|传送|发给|发送|分享|保存|写入|删除|复制|粘贴|调[整高低到节]|设置|搜索|联网|拍照|通知|提醒|" +
            "文件|相册|位置|天气|剪贴板|蓝牙|网络|wifi|wi-fi|工具|调用|https?://|[a-z]+[._][a-z]+|" +
            "\\b(?:send|save|set|share|open|export|delete|search|file|run|call|device|phone)\\b",
    )
    private val writing = Regex(
        "^(?:请|帮我|请帮我)?(?:用.{1,12}?)?(?:解释|介绍|翻译|改写|润色|写一|什么是|为什么|讲一个)|" +
            "^(?:explain|translate|write a|what is|tell me a)\\b",
    )
    private val recall = Regex("^(?:你还记得|还记得|我的偏好|我喜欢什么|你记得|你记住了什么|what do you remember|do you remember)")
    private val greeting = Regex("(?:你好|您好|早上好|晚上好|谢谢|hi|hello|thanks)[！!。,.，?？ ]*")

    private val sequence = Regex(
        "^(?:请|帮我|请帮我)?先(.+?)[，,、 ]*(?:然后|再)(.+)$|^(.+?),? then (.+)$",
        RegexOption.IGNORE_CASE,
    )

    fun readThenAct(request: String): LlmPlanner.ReadThenAct? {
        if (request.length !in 1..300) return null
        val parts = sequence.matchEntire(request.trim())?.groupValues ?: return null
        val reads = select(parts[1] + parts[3])?.takeIf { it.isNotEmpty() && directReads.containsAll(it) } ?: return null
        val suffix = (parts[2] + parts[4]).trim()
        val tool = when (val action = PhoneCommand.parse(suffix)) {
            is PhoneCommand.Open -> PhoneTool.OPEN
            is PhoneCommand.Adjust -> if (action.brightness) PhoneTool.LIGHT_DELTA else PhoneTool.VOLUME_DELTA
            is PhoneCommand.Level -> if (action.brightness) PhoneTool.BRIGHTNESS else PhoneTool.VOLUME
            else -> if (Regex("(?i)(open|launch) [a-z0-9 ._-]{1,32}").matches(suffix)) PhoneTool.OPEN else return null
        }
        return LlmPlanner.ReadThenAct(reads, tool.id)
    }

    fun select(request: String): Set<String>? {
        val text = request.trim().lowercase()
        if (text.length !in 1..400) return null
        if (greeting.matches(text)) return emptySet()
        val matches = readings.filterValues { it.containsMatchIn(text) }
        if (matches.isEmpty()) {
            return if ((writing.containsMatchIn(text) || recall.containsMatchIn(text)) && !action.containsMatchIn(text)) {
                emptySet()
            } else null
        }
        if (!query.containsMatchIn(text)) return null
        // Only combine independent device measurements, never records or actions.
        if ("record.latest_completed" in matches &&
            (matches.size != 1 || ("最新" !in text && "最近" !in text))
        ) return null
        val parts = text.split('。', '！', '？', '\n').map(String::trim).filter(String::isNotEmpty)
        val requested = mutableSetOf<String>()
        for ((index, part) in parts.withIndex()) {
            if (index > 0 && presentation.matches(part) && !action.containsMatchIn(part)) continue
            var rest = part
            for ((id, field) in matches) {
                if (field.containsMatchIn(rest)) {
                    requested += id
                    rest = field.replace(rest, "")
                }
            }
            if (requested.isEmpty() || fillers.replace(rest, "").isNotEmpty()) return null
        }
        return requested.takeIf { it.isNotEmpty() }
    }
}
