package com.morainet.mcos.android.demo.voice

import android.Manifest
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import java.io.File
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.vosk.Model
import org.vosk.Recognizer

private const val SAMPLE_RATE = 16000
private val chineseBoundary = Regex("(?<=\\p{IsHan})\\s+(?=\\p{IsHan})")

internal fun speechText(json: String, key: String): String =
    Json.parseToJsonElement(json).jsonObject[key]?.jsonPrimitive?.contentOrNull.orEmpty()
        .trim().replace(chineseBoundary, "")

/** Preserve both sides of the cursor and the original selection when nothing was recognized. */
internal fun insertSpeech(text: String, start: Int, end: Int, spoken: String): Pair<String, Int> {
    if (spoken.isBlank()) return text to end
    val left = minOf(start, end)
    val right = maxOf(start, end)
    fun Char?.word() = this != null && code < 128 && isLetterOrDigit()
    val prefix = if (text.getOrNull(left - 1).word() && spoken.first().word()) " " else ""
    val suffix = if (text.getOrNull(right).word() && spoken.last().word()) " " else ""
    val addition = prefix + spoken + suffix
    return text.replaceRange(left, right, addition) to (left + addition.length)
}

/** RMS in dBFS, with a quiet floor and headroom for normal speech. */
internal fun speechLevel(samples: ShortArray, count: Int): Float {
    if (count == 0) return 0f
    var power = 0.0
    for (i in 0 until count) power += samples[i].toDouble() * samples[i]
    if (power == 0.0) return 0f
    val db = 10 * log10(power / count / (32768.0 * 32768.0))
    // Expand the upper range so stressed syllables stand out on loud microphones.
    return ((db + 55) / 53).coerceIn(0.0, 1.0).pow(2.5).toFloat()
}

/** A bounded queue keeps the meter responsive during short native decoding stalls. */
internal suspend fun decodeSpeech(
    recognizer: Recognizer,
    read: (ShortArray) -> Int,
    meter: (Float, Int) -> Unit,
    preview: (String) -> Unit,
): String {
    var samples = 0
    var heard = false
    var result = ""
    flow {
        var captured = 0
        while (captured < SAMPLE_RATE * 60) {
            currentCoroutineContext().ensureActive()
            val buffer = ShortArray(SAMPLE_RATE / 20)
            val count = read(buffer)
            if (count == 0) break
            check(count > 0)
            captured += count
            meter(speechLevel(buffer, count), captured / SAMPLE_RATE)
            emit(if (count == buffer.size) buffer else buffer.copyOf(count))
        }
    }.buffer(20).firstOrNull { buffer ->
        samples += buffer.size
        if (recognizer.acceptWaveForm(buffer, buffer.size)) {
            result = speechText(recognizer.result, "text")
            if (result.isNotBlank()) return@firstOrNull true
        }
        val partial = speechText(recognizer.partialResult, "partial")
        heard = heard || partial.isNotBlank()
        preview(partial)
        !heard && samples >= SAMPLE_RATE * 10
    }
    return result.ifBlank { speechText(recognizer.finalResult, "text") }
}

@RequiresPermission(Manifest.permission.RECORD_AUDIO)
internal suspend fun dictate(
    directory: File,
    finished: () -> Boolean,
    meter: (Float, Int) -> Unit,
    preview: (String) -> Unit,
): String = withContext(Dispatchers.IO) {
    Model(directory.absolutePath).use { model ->
        Recognizer(model, SAMPLE_RATE.toFloat()).use { recognizer ->
            currentCoroutineContext().ensureActive()
            val channels = AudioFormat.CHANNEL_IN_MONO
            val encoding = AudioFormat.ENCODING_PCM_16BIT
            val minBytes = AudioRecord.getMinBufferSize(SAMPLE_RATE, channels, encoding)
            check(minBytes > 0)
            val input = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE, channels, encoding,
                maxOf(minBytes, SAMPLE_RATE * 2),
            )
            try {
                check(input.state == AudioRecord.STATE_INITIALIZED)
                currentCoroutineContext().ensureActive()
                input.startRecording()
                check(input.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                decodeSpeech(recognizer, { buffer ->
                    if (finished()) 0 else input.read(buffer, 0, buffer.size)
                }, meter, preview)
            } finally {
                input.release()
            }
        }
    }
}
