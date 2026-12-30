package com.morainet.mcos.android.demo.voice

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Keep downloaded weights out of backups. Only a complete, verified model becomes visible. */
internal object VoiceModel {
    private const val NAME = "vosk-model-small-cn-0.22"
    private const val BYTES = 43898754L
    private const val SHA256 = "3af8b0e7e0f835ae9d414ce5df580237a3cfb08d586c9fbbb0f7ff29ad5b14ba"
    private val lock = Mutex()

    fun directory(root: File) = File(root, NAME)

    suspend fun prepare(root: File, progress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        lock.withLock {
            val target = directory(root)
            if (target.isDirectory) return@withLock
            val archive = File(root, "$NAME.zip")
            if (archive.length() != BYTES) download(archive, progress)
            val digest = MessageDigest.getInstance("SHA-256")
            archive.inputStream().buffered().use { input ->
                val buffer = ByteArray(65536)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            if (archive.length() != BYTES || digest.digest().joinToString("") { "%02x".format(it) } != SHA256) {
                archive.delete()
                error("Voice model verification failed")
            }
            val staging = File(root, "$NAME.pending")
            try {
                staging.deleteRecursively()
                check(staging.mkdirs())
                val prefix = staging.canonicalPath + File.separator
                ZipInputStream(archive.inputStream().buffered()).use { zip ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val entry = zip.nextEntry ?: break
                        if (entry.isDirectory) continue
                        check(entry.name.startsWith("$NAME/"))
                        val file = File(staging, entry.name.removePrefix("$NAME/"))
                        check(file.canonicalPath.startsWith(prefix))
                        file.parentFile?.mkdirs()
                        file.outputStream().use { zip.copyTo(it, 65536) }
                    }
                }
                currentCoroutineContext().ensureActive()
                check(File(staging, "am/final.mdl").isFile && staging.renameTo(target))
                archive.delete()
            } finally {
                staging.deleteRecursively()
            }
        }
    }

    private suspend fun download(archive: File, progress: (Int) -> Unit) {
        val offset = archive.length().takeIf { it in 1 until BYTES } ?: 0L
        val connection = URL("https://alphacephei.com/vosk/models/$NAME.zip").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (offset > 0) connection.setRequestProperty("Range", "bytes=$offset-")
            val resume = connection.responseCode == 206 && offset > 0
            check(resume || connection.responseCode == 200)
            var bytes = if (resume) offset else 0L
            var last = -1
            connection.inputStream.use { input ->
                FileOutputStream(archive, resume).use { output ->
                    val buffer = ByteArray(65536)
                    while (bytes < BYTES) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        check(count > 0 && bytes + count <= BYTES)
                        output.write(buffer, 0, count)
                        bytes += count
                        val percent = (bytes * 100 / BYTES).toInt()
                        if (percent != last) withContext(Dispatchers.Main.immediate) {
                            last = percent
                            progress(percent)
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
