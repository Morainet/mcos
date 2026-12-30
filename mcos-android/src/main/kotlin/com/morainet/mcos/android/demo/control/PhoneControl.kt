package com.morainet.mcos.android.demo.control

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.sdk.DeviceInfoService
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException

private val settings = mapOf(
    "settings" to Settings.ACTION_SETTINGS,
    "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
    "wifi" to Settings.ACTION_WIFI_SETTINGS,
    "network" to Settings.ACTION_WIRELESS_SETTINGS,
    "display" to Settings.ACTION_DISPLAY_SETTINGS,
    "sound" to Settings.ACTION_SOUND_SETTINGS,
    "apps" to Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
    "设置" to Settings.ACTION_SETTINGS,
    "系统设置" to Settings.ACTION_SETTINGS,
    "蓝牙设置" to Settings.ACTION_BLUETOOTH_SETTINGS,
    "WiFi设置" to Settings.ACTION_WIFI_SETTINGS,
    "WLAN设置" to Settings.ACTION_WIFI_SETTINGS,
    "网络设置" to Settings.ACTION_WIRELESS_SETTINGS,
    "显示设置" to Settings.ACTION_DISPLAY_SETTINGS,
    "声音设置" to Settings.ACTION_SOUND_SETTINGS,
    "应用管理" to Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
)

private fun Context.launcher(label: String): Intent? {
    settings.entries.firstOrNull { it.key.equals(label, ignoreCase = true) }?.let { return Intent(it.value) }
    if (label.equals("calculator", true)) return Intent.makeMainSelectorActivity(
        Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR,
    )
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val match = packageManager.queryIntentActivities(query, 0).singleOrNull {
        it.activityInfo.exported && it.loadLabel(packageManager).toString().equals(label, ignoreCase = true)
    } ?: return null
    return query.setClassName(match.activityInfo.packageName, match.activityInfo.name)
}

internal class PhoneControlEngine(private val context: Context, private val device: DeviceInfoService?) {
    data class Outcome(val success: Boolean, val message: String)

    suspend fun execute(command: PhoneCommand): Outcome = with(context) {
        val failed = Outcome(false, getString(R.string.control_failed))
        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) return failed
        try {
            when (command) {
                PhoneCommand.InvalidLevel -> Outcome(false, getString(R.string.control_bounds))
                is PhoneCommand.Level, is PhoneCommand.Adjust, is PhoneCommand.Undo ->
                    PhoneChanges.mutex.withLock {
                        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) failed
                        else changeLevel(command) ?: failed
                    }
                is PhoneCommand.Open -> {
                    val intent = launcher(command.label) ?: return Outcome(false, getString(R.string.control_missing))
                    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    Outcome(true, getString(R.string.control_launched, command.label))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed
        }
    }

    private suspend fun read(brightness: Boolean): PhoneLevel? {
        if (brightness) {
            val screen = device?.brightness() ?: return null
            if (screen.level !in 0..255) return null
            return PhoneLevel(true, screen.level, 255, screen.auto)
        }
        val audio = context.getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (audio.isVolumeFixed || max <= 0 || current !in 0..max) return null
        return PhoneLevel(false, current, max)
    }

    private suspend fun changeLevel(command: PhoneCommand): Outcome? {
        val expired = Outcome(false, context.getString(R.string.control_undo_missing))
        val undo = (command as? PhoneCommand.Undo)?.change
        val brightness = when (command) {
            is PhoneCommand.Level -> command.brightness
            is PhoneCommand.Adjust -> command.brightness
            is PhoneCommand.Undo -> undo?.before?.brightness ?: return expired
            else -> return null
        }
        val before = read(brightness) ?: return null
        val target = if (undo != null) {
            if (undo !== PhoneChanges.last || !undo.canRestore(before, SystemClock.elapsedRealtime())) return expired
            undo.before
        } else before.target(command) ?: return null
        if (before == target) return Outcome(true, context.getString(R.string.control_unchanged))
        if (brightness) {
            device?.setBrightness(target.value) ?: return null
            if (target.auto && !Settings.System.putInt(
                    context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                )) return null
        } else {
            context.getSystemService(AudioManager::class.java).setStreamVolume(
                AudioManager.STREAM_MUSIC, target.value, AudioManager.FLAG_SHOW_UI,
            )
        }
        val actual = read(brightness) ?: return null
        if (actual != target && !(target.auto && actual.auto)) return null
        PhoneChanges.last = if (undo == null) LevelChange(before, actual, SystemClock.elapsedRealtime()) else null
        val message = when {
            actual.auto -> context.getString(R.string.control_auto_done)
            brightness -> context.getString(R.string.control_light_done, actual.percent)
            else -> context.getString(R.string.control_sound_done, actual.value, actual.max, actual.percent)
        }
        return Outcome(true, message)
    }
}
