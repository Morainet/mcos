package com.morainet.mcos.android.demo.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationToolsTest {
    @Test
    fun orderedPhoneTaskSeparatesLocalChecksFromApproval() {
        val task = requireNotNull(ConversationTools.readThenAct("先查看电量和媒体音量，再打开计算器"))
        assertEquals(setOf("sys.device.battery", "sys.device.volume"), task.reads)
        assertEquals("phone.open", task.action)
        assertEquals("phone.volume", ConversationTools.readThenAct("先查电量然后把音量调到30%")?.action)
        assertEquals("phone.adjust_volume", ConversationTools.readThenAct("先查电量再把媒体音量调高一点")?.action)
        assertNull(ConversationTools.readThenAct("先查电量再把音量调到120%"))
        assertNull(ConversationTools.readThenAct("先发送消息，再打开计算器"))
        assertNull(ConversationTools.readThenAct("先查电量，再发给别人"))
    }

    @Test
    fun singleReadWithPresentationStillOffersTheRealTool() {
        val request = "帮我查一下这台手机现在的电量、充电状态和电池温度。请用电池工具读取，别改设置。" +
            "用表格列出实测值，然后用两三句话说明这些读数能告诉我什么、还看不出什么。"
        listOf(request, "查询电量", "手机还剩多少电", "手机电量还有多少？", "请查询电池状态", "Check my battery level").forEach {
            assertEquals(it, setOf("sys.device.battery"), ConversationTools.select(it))
        }
        assertEquals(setOf("sys.device.screen"), ConversationTools.select("查看屏幕分辨率"))
        assertEquals(setOf("sys.device.volume"), ConversationTools.select("查一下媒体音量"))
        assertEquals(setOf("record.latest_completed"), ConversationTools.select("查询最近完成的巡检记录"))
    }

    @Test
    fun deviceBatchIncludesOnlyRequestedMeasurements() {
        assertEquals(ConversationTools.directReads, ConversationTools.select("查询电量、屏幕亮度、屏幕分辨率和媒体音量"))
        assertEquals(ConversationTools.directReads, ConversationTools.select("Check battery and screen resolution and media volume"))

        val pair = setOf("sys.device.battery", "sys.device.volume")
        assertEquals(pair, ConversationTools.select("查电量和音量"))
        assertEquals(pair, ConversationTools.select("Check battery and media volume"))
        assertEquals(
            pair + "sys.device.screen",
            ConversationTools.select("帮我查一下这台手机的电量、充电状态、电池温度、屏幕分辨率和媒体音量。请用表格列出实测值。"),
        )
        assertEquals(setOf("sys.device.battery"), ConversationTools.select("查电量。用一句话解释音量的含义"))
        assertNull(ConversationTools.select("查电量和屏幕分辨率。用表格列出并发送给我"))
    }

    @Test
    fun ambiguousRequestsAndActionsKeepTheCatalog() {
        listOf(
            "接着上次的操作", "电池怎么保养", "查电量和音量然后把音量调低", "查询最近完成的巡检记录和电量", "帮我查电量，然后发给小王",
            "查电池状态。用表格展示后保存到文件", "帮我把音量调低", "查询并导出最近的巡检记录",
            "查一下上次提到的设备", "请解释这个文件", "what is my location and send it",
        ).forEach { assertNull(it, ConversationTools.select(it)) }
    }

    @Test
    fun greetingsAndStandaloneWritingNeedNoToolSchemas() {
        listOf("你好！", "用三句话解释什么是流式输出。", "写一首春天的诗", "Explain photosynthesis").forEach {
            assertEquals(it, emptySet<String>(), ConversationTools.select(it))
        }
    }
}
