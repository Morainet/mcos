package com.morainet.mcos.android.demo.control

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import com.morainet.mcos.android.demo.R
import com.morainet.mcos.sdk.DeviceInfoService
import kotlin.math.roundToInt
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
                is PhoneCommand.Level -> {
                    if (command.percent !in (if (command.brightness) 5 else 0)..100) return failed
                    if (command.brightness) {
                        val host = device ?: return failed
                        val level = (command.percent * 255 / 100.0).roundToInt()
                        host.setBrightness(level)
                        val actual = host.brightness()
                        if (actual.auto || actual.level != level) return failed
                        Outcome(true, getString(R.string.control_light_done, command.percent))
                    } else {
                        val audio = getSystemService(AudioManager::class.java)
                        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        if (max <= 0 || audio.isVolumeFixed) return failed
                        val level = (max * command.percent / 100.0).roundToInt()
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, AudioManager.FLAG_SHOW_UI)
                        val actual = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                        Outcome(actual == level, getString(
                            R.string.control_sound_done, actual, max, (actual * 100.0 / max).roundToInt(),
                        ))
                    }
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
}
