package com.morainet.mcos.android.demo.chat

import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraCaptureTest {
    @Test fun cancellationAndImportCleanUpTemporaryFiles() = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val camera = CameraCapture(app)
        val cancelled = camera.create()
        camera.complete(cancelled, false) { error("Cancelled photo must not be imported") }
        assertFalse(cancelled.exists())
        val cache = File(app.cacheDir, "attachment-test-${UUID.randomUUID()}")
        val store = ChatImageStore(object : ContextWrapper(app) {
            override fun getCacheDir() = cache
        })
        val target = camera.create()
        try {
            val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
            app.contentResolver.openOutputStream(camera.uri(target))!!.use {
                assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it))
            }
            bitmap.recycle()
            var id = ""
            coroutineScope {
                camera.complete(target, true) { uri -> launch { id = store.import(uri) } }
            }
            assertFalse(target.exists())
            val bytes = requireNotNull(store.read(id))
            assertEquals(64, BitmapFactory.decodeByteArray(bytes, 0, bytes.size).width)
            assertFalse(File(cache, "chat-images/$id").readBytes().contentEquals(bytes))
        } finally {
            target.delete()
            cache.deleteRecursively()
        }
    }
}
