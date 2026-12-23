package com.max.assistant.hardware

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import com.max.assistant.domain.model.DeviceStatus
import java.util.Locale

/**
 * Module 5: Android Hardware & System Controller using official Android APIs and intents.
 */
class DeviceController(private val context: Context) {

    private var torchEnabled = false
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    fun getDeviceStatus(): DeviceStatus {
        val (batteryPercent, isCharging) = readBattery()
        val volumePercent = readMediaVolumePercent()
        val brightnessPercent = readBrightnessPercent()
        val wifiOn = try {
            wifiManager?.isWifiEnabled == true
        } catch (_: Exception) {
            false
        }
        val btOn = try {
            bluetoothManager?.adapter?.isEnabled == true
        } catch (_: Exception) {
            false
        }
        return DeviceStatus(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            isTorchOn = torchEnabled,
            mediaVolumePercent = volumePercent,
            brightnessPercent = brightnessPercent,
            isWifiEnabled = wifiOn,
            isBluetoothEnabled = btOn
        )
    }

    fun readBattery(): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return percent to charging
    }

    fun setTorch(enable: Boolean): Result<Boolean> {
        val manager = cameraManager
            ?: return Result.failure(IllegalStateException("Camera service unavailable."))
        return try {
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result.failure(IllegalStateException("No flashlight available on this device."))

            manager.setTorchMode(cameraId, enable)
            torchEnabled = enable
            Result.success(enable)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun setMediaVolumePercent(percent: Int): Int {
        val manager = audioManager ?: return 0
        val maxVol = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val clamped = percent.coerceIn(0, 100)
        val target = (maxVol * clamped / 100f).toInt().coerceIn(0, maxVol)
        manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return (target * 100) / maxVol
    }

    private fun readMediaVolumePercent(): Int {
        val manager = audioManager ?: return 0
        val maxVol = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (current * 100) / maxVol
    }

    fun canWriteBrightness(): Boolean = Settings.System.canWrite(context)

    fun setBrightnessPercent(percent: Int): Result<Int> {
        if (!canWriteBrightness()) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return Result.failure(SecurityException("Please grant Modify System Settings permission to adjust brightness."))
        }
        return try {
            val clamped = percent.coerceIn(5, 100)
            val value = (clamped * 255 / 100f).toInt().coerceIn(10, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value
            )
            Result.success(clamped)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readBrightnessPercent(): Int = try {
        val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        ((raw / 255f) * 100).toInt().coerceIn(0, 100)
    } catch (_: Exception) {
        60
    }

    fun openWifiSettings() {
        val action = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_WIFI
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        launchIntent(Intent(action))
    }

    fun openBluetoothSettings() {
        launchIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }

    fun openSystemSettings(section: String = "general") {
        val action = when (section) {
            "overlay" -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "notifications" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "app" -> Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action)
        if (action == Settings.ACTION_MANAGE_OVERLAY_PERMISSION ||
            action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS
        ) {
            intent.data = android.net.Uri.parse("package:${context.packageName}")
        }
        launchIntent(intent)
    }

    fun setAlarm(hour24: Int, minute: Int, label: String = "MAX Alarm"): Result<String> {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour24.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(String.format(Locale.ROOT, "%02d:%02d", hour24, minute))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchAppByName(query: String): Result<String> {
        val normalized = query.trim().lowercase(Locale.ROOT)
        val knownPackages = mapOf(
            "youtube" to "com.google.android.youtube",
            "whatsapp" to "com.whatsapp",
            "instagram" to "com.instagram.android",
            "chrome" to "com.android.chrome",
            "camera" to "com.android.camera",
            "maps" to "com.google.android.apps.maps",
            "spotify" to "com.spotify.music",
            "gmail" to "com.google.android.gm"
        )

        val pm = context.packageManager
        knownPackages.entries.firstOrNull { normalized.contains(it.key) }?.let { (label, pkg) ->
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return Result.success(label.replaceFirstChar { it.uppercase() })
            }
        }

        // Dynamic search across installed launcher apps
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT).contains(normalized)
        }
        if (match != null) {
            val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return Result.success(match.loadLabel(pm).toString())
            }
        }
        return Result.failure(IllegalArgumentException("App '$query' not found on device."))
    }

    private fun launchIntent(intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
