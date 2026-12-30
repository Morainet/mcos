package com.morainet.mcos.android.demo.voice

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.vosk.Model
import org.vosk.Recognizer

/** Optional device fixture: local model (or its verified zip) plus 16 kHz mono PCM in the test cache. */
class OfflineSpeechTest {
    @Test fun decodeMandarinWithoutMicrophone() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val sample = File(app.cacheDir, "mcos-voice-test.pcm")
        assumeTrue(sample.isFile)
        val root = app.noBackupFilesDir
        VoiceModel.prepare(root) {}
        val audio = ByteBuffer.wrap(sample.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val levels = mutableListOf<Float>()
        val spoken = Model(VoiceModel.directory(root).absolutePath).use { model ->
            Recognizer(model, 16000f).use { recognizer ->
                decodeSpeech(recognizer, { bytes ->
                    val count = minOf(audio.remaining(), bytes.size)
                    audio.get(bytes, 0, count)
                    count
                }, { level, _ -> levels.add(level) }) { }
            }
        }
        assertTrue(levels.size >= 20 && levels.max() - levels.min() > 0.3f)
        assertEquals("帮我查询一下手机电量", spoken)
        assertEquals("请$spoken", insertSpeech("请", 1, 1, spoken).first)
    }
}
