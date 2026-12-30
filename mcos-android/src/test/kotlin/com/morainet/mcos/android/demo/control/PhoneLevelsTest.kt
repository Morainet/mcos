package com.morainet.mcos.android.demo.control

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLevelsTest {
    @Test fun localCommandsRequireAnExplicitAdjustment() {
        assertEquals(PhoneCommand.Adjust(false, -1), PhoneCommand.local("媒体音量调低一档", true))
        assertEquals(PhoneCommand.Adjust(false, 1), PhoneCommand.local("请帮我把声音调大一点", false))
        assertEquals(PhoneCommand.Adjust(false, -1), PhoneCommand.parse("再小声一点"))
        assertEquals(PhoneCommand.Adjust(true, 10), PhoneCommand.parse("屏幕亮一点"))
        assertEquals(PhoneCommand.Adjust(true, -20), PhoneCommand.parse("将屏幕亮度降低百分之二十"))
        assertEquals(PhoneCommand.Adjust(true, -5), PhoneCommand.parse("亮度调低5%"))
        assertTrue(PhoneCommand.local("撤销上次调节", true) is PhoneCommand.Undo)
        listOf("不要调低音量", "声音小一点好吗", "亮度调高一档", "调高一点", "调暗一点再打开设置",
            "音量亮一点", "撤销", "亮度调高到20%", "铃声音量调高一档").forEach {
            assertNull(it, PhoneCommand.parse(it))
        }
    }

    @Test fun deviceStepsAndDisplayBounds() {
        val audio = PhoneLevel(false, 14, 15)
        assertEquals(15, audio.target(PhoneCommand.Adjust(false, 2))?.value)
        assertEquals(13, audio.target(PhoneCommand.Adjust(false, -1))?.value)
        assertNull(audio.target(PhoneCommand.Adjust(true, -1)))
        val light = PhoneLevel(true, 25, 255, true)
        assertEquals(PhoneLevel(true, 13, 255), light.target(PhoneCommand.Adjust(true, -30)))
        assertEquals(51, light.target(PhoneCommand.Adjust(true, 10))?.value)
        val low = light.copy(value = 3)
        assertEquals(low, low.target(PhoneCommand.Adjust(true, -10)))
        val change = LevelChange(audio, audio.copy(value = 13), 100L)
        assertTrue(change.canRestore(change.after, 200L))
        assertFalse(change.canRestore(change.after, 300101L))
        assertFalse(change.canRestore(audio, 200L))
        assertFalse(change.canRestore(change.after.copy(max = 16), 200L))
    }

    @Test fun toolArgumentsAreTypedAndBounded() {
        val volume = PhoneTool.VOLUME_DELTA
        assertEquals(PhoneCommand.Adjust(false, -1), volume.decode(buildJsonObject { put("delta", -1) }))
        assertNull(volume.decode(buildJsonObject { put("delta", 0) }))
        assertNull(volume.decode(buildJsonObject { put("delta", "2") }))
        assertNull(volume.decode(buildJsonObject { put("delta", 11) }))
        assertNull(volume.decode(buildJsonObject { put("percent", 2) }))
        assertEquals(PhoneCommand.Adjust(true, 20), PhoneTool.LIGHT_DELTA.decode(buildJsonObject { put("delta", 20) }))
    }
}
