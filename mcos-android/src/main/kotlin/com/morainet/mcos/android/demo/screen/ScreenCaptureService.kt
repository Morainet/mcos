package com.morainet.mcos.android.demo.screen

import android.app.Activity
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import com.morainet.mcos.android.demo.MainActivity
import com.morainet.mcos.android.demo.R
import kotlinx.coroutines.flow.MutableStateFlow

internal sealed interface CaptureState {
    data object Idle : CaptureState
    data class Waiting(val seconds: Int) : CaptureState
    data class Review(val image: Bitmap) : CaptureState
    data object Failed : CaptureState
}

/** One explicit system grant, one virtual display, one frame. No audio, disk or network. */
class ScreenCaptureService : Service() {
    internal companion object {
        const val PREVIOUS = "previous"
        const val GRANT = "projection"
        private const val CHANNEL = "screen_capture"
        private const val STOP = "stop"
        private const val ID = 3704
        private const val READY = 3705
        private var reviewNotifications: NotificationManager? = null

        fun reviewed() {
            reviewNotifications?.cancel(READY)
            reviewNotifications = null
        }

        val state = MutableStateFlow<CaptureState>(CaptureState.Idle)
        private val expiry = Handler(Looper.getMainLooper())

        fun clear() {
            reviewed()
            expiry.removeCallbacksAndMessages(null)
            state.value = CaptureState.Idle
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var closed = false
    private val callback = object : MediaProjection.Callback() {
        override fun onStop() = finish(CaptureState.Failed)
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP || intent == null) {
            finish(CaptureState.Idle)
            return START_NOT_STICKY
        }
        if (projection != null || closed) return START_NOT_STICKY
        try {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.screen_title), NotificationManager.IMPORTANCE_LOW),
            )
            val stop = PendingIntent.getService(
                this, 0, Intent(this, javaClass).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_camera)
                .setContentTitle(getString(R.string.screen_title))
                .setContentText(getString(R.string.screen_switch))
                .setOngoing(true)
                .addAction(Notification.Action.Builder(null, getString(R.string.workspace_cancel), stop).build())
                .build()
            startForeground(ID, notification)
            @Suppress("DEPRECATION")
            val grant = requireNotNull(intent.getParcelableExtra<Intent>(GRANT))
            projection = requireNotNull(
                getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK, grant),
            )
            projection?.registerCallback(callback, handler)
            val previous = intent.getBooleanExtra(PREVIOUS, false)
            countdown(if (previous) 2 else 6)
        } catch (_: Exception) {
            finish(CaptureState.Failed)
        }
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun countdown(seconds: Int) {
        if (closed) return
        try {
            check(!getSystemService(KeyguardManager::class.java).isKeyguardLocked)
            state.value = CaptureState.Waiting(seconds)
            if (seconds > 0) {
                handler.postDelayed({ countdown(seconds - 1) }, 1000)
                return
            }
            val metrics = DisplayMetrics()
            getSystemService(WindowManager::class.java).defaultDisplay.getRealMetrics(metrics)
            val scale = minOf(1f, 1600f / maxOf(metrics.widthPixels, metrics.heightPixels))
            val w = (metrics.widthPixels * scale).toInt()
            val h = (metrics.heightPixels * scale).toInt()
            val source = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            reader = source
            source.setOnImageAvailableListener({ readFrame(it) }, handler)
            display = requireNotNull(projection?.createVirtualDisplay(
                "MCOS snapshot", w, h, metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                source.surface, null, handler,
            ))
            handler.postDelayed({ finish(CaptureState.Failed) }, 3000)
        } catch (_: Exception) {
            finish(CaptureState.Failed)
        }
    }

    private fun readFrame(source: ImageReader) {
        if (closed) return
        try {
            check(!getSystemService(KeyguardManager::class.java).isKeyguardLocked)
            val bitmap = source.acquireLatestImage()?.use { image ->
                val plane = image.planes.first()
                require(plane.pixelStride == 4)
                val buffer = plane.buffer
                val bytes = ByteArray(image.width * 4)
                val pixels = IntArray(image.width * image.height)
                for (y in 0 until image.height) {
                    buffer.position(y * plane.rowStride)
                    buffer.get(bytes)
                    for (x in 0 until image.width) {
                        val i = x * 4
                        pixels[y * image.width + x] = Color.rgb(
                            bytes[i].toInt() and 255, bytes[i + 1].toInt() and 255, bytes[i + 2].toInt() and 255,
                        )
                    }
                }
                check(pixels.any { it != pixels[0] })
                Bitmap.createBitmap(pixels, image.width, image.height, Bitmap.Config.ARGB_8888)
            } ?: return
            finish(CaptureState.Review(bitmap))
        } catch (_: Exception) {
            finish(CaptureState.Failed)
        }
    }

    private fun finish(next: CaptureState) {
        if (closed) return
        closed = true
        handler.removeCallbacksAndMessages(null)
        reader?.setOnImageAvailableListener(null, null)
        display?.release()
        reader?.close()
        projection?.unregisterCallback(callback)
        projection?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        clear()
        state.value = next
        if (next is CaptureState.Review) expiry.postDelayed({ clear() }, 120_000)
        if (next is CaptureState.Review) {
            val open = PendingIntent.getActivity(
                this, READY, Intent(this, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ), PendingIntent.FLAG_IMMUTABLE,
            )
            val manager = applicationContext.getSystemService(NotificationManager::class.java)
            if (manager.areNotificationsEnabled()) {
                reviewNotifications = manager
                runCatching {
                    manager.notify(READY, Notification.Builder(this, CHANNEL)
                        .setContentTitle(getString(R.string.screen_ready))
                        .setSmallIcon(android.R.drawable.ic_menu_camera)
                        .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(120_000).build())
                }
            }
        }
        stopSelf()
    }

    override fun onDestroy() {
        finish(CaptureState.Idle)
        super.onDestroy()
    }
}
