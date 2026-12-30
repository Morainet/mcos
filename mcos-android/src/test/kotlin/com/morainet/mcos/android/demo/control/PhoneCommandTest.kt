package com.morainet.mcos.android.demo.control

import com.morainet.mcos.sdk.SideEffectClass
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneCommandTest {
    @Test fun recognizesOnlyExplicitSettings() {
        assertEquals(PhoneCommand.Level(false, 30), PhoneCommand.parse("请帮我把媒体音量调到30%"))
        assertEquals(PhoneCommand.Level(true, 55), PhoneCommand.parse("把屏幕亮度调到百分之55"))
        assertEquals(PhoneCommand.InvalidLevel, PhoneCommand.parse("亮度调到0%"))
        assertEquals(PhoneCommand.InvalidLevel, PhoneCommand.parse("音量调到101%"))
        assertEquals(PhoneCommand.Level(false, 30), PhoneCommand.parse("音量调到百分之三十"))
        assertEquals(PhoneCommand.Level(true, 15), PhoneCommand.parse("亮度调到百分之十五"))
        assertEquals(PhoneCommand.Level(false, 100), PhoneCommand.parse("音量调到百分之一百"))
        assertNull(PhoneCommand.parse("音量是多少"))
        assertNull(PhoneCommand.parse("如何打开微信"))
        assertNull(PhoneCommand.parse("不要把亮度调到30%"))
        assertNull(PhoneCommand.parse("把音量调到30%并打开微信"))
    }

    @Test fun doesNotInterpretArbitraryUiActions() {
        assertEquals(PhoneCommand.Open("微信"), PhoneCommand.parse("打开微信"))
        assertNull(PhoneCommand.parse("打开微信，点击发送"))
        assertNull(PhoneCommand.parse("打开设置，搜索蓝牙，然后点击开启"))
    }

    @Test fun modelArgumentsAreTypedBoundedAndRequireApproval() {
        PhoneTool.entries.forEach { assertEquals(SideEffectClass.control, it.entry().sideEffectClass) }
        assertEquals(PhoneCommand.Level(false, 33), PhoneTool.VOLUME.decode(buildJsonObject { put("percent", 33) }))
        assertEquals(PhoneCommand.Open("计算器"), PhoneTool.OPEN.decode(buildJsonObject { put("label", "计算器") }))
        assertNull(PhoneTool.VOLUME.decode(buildJsonObject { put("percent", "30") }))
        assertNull(PhoneTool.VOLUME.decode(buildJsonObject { put("percent", 101) }))
        assertNull(PhoneTool.BRIGHTNESS.decode(buildJsonObject { put("percent", 1) }))
        assertNull(PhoneTool.OPEN.decode(buildJsonObject { put("label", "intent://evil") }))
        assertNull(PhoneTool.OPEN.decode(buildJsonObject { put("label", "相机"); put("extra", "data") }))
    }
}
