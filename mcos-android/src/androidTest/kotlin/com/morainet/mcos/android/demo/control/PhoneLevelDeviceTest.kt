package com.morainet.mcos.android.demo.control

import android.media.AudioManager
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PhoneLevelDeviceTest {
    @Test fun adjustOnceAndRestore() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("temporaryMediaStep") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val audio = context.getSystemService(AudioManager::class.java)
        val stream = AudioManager.STREAM_MUSIC
        val before = audio.getStreamVolume(stream)
        val down = before > 1
        val expected = before + if (down) -1 else 1
        val command = requireNotNull(PhoneCommand.local(if (down) "媒体音量调低一档" else "大声一点", true))
        runBlocking {
            try {
                val adjusted = PhoneControlEngine(context, null).execute(command)
                assertTrue(adjusted.message, adjusted.success)
                val after = audio.getStreamVolume(stream)
                assertEquals(expected, after)
                val undo = requireNotNull(PhoneCommand.local("撤销上次调节", true))
                val restored = PhoneControlEngine(context, null).execute(undo)
                assertTrue(restored.message, restored.success)
                assertEquals(before, audio.getStreamVolume(stream))
                assertFalse(PhoneControlEngine(context, null).execute(undo).success)
                Log.i("McosLevelTest", "media $before -> $after -> ${audio.getStreamVolume(stream)}, replay rejected")
            } finally {
                if (audio.getStreamVolume(stream) == expected) audio.setStreamVolume(stream, before, 0)
                assertEquals(before, audio.getStreamVolume(stream))
            }
        }
    }
}
