package com.max.assistant.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.max.assistant.data.local.MaxDatabase
import com.max.assistant.data.local.SecurityEventEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Module 3: Anti-Theft Siren Guard Foreground Service.
 *
 * Monitors accelerometer movement and charging cable disconnect while armed.
 * Plays a configurable alarm siren and logs every event locally in Room.
 */
class AntiTheftService : Service(), SensorEventListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var activeRingtone: Ringtone? = null
    private var sensitivity: Float = 0.65f
    private var armedTimestampMs: Long = 0L
    private var lastTriggerMs: Long = 0L

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_POWER_DISCONNECTED && _isArmed.value) {
                triggerAlarm("CHARGER_DISCONNECTED", "Charging cable was disconnected while guard was armed.")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        registerReceiver(powerReceiver, IntentFilter(Intent.ACTION_POWER_DISCONNECTED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ARM -> {
                sensitivity = intent.getFloatExtra(EXTRA_SENSITIVITY, 0.65f).coerceIn(0.2f, 1.0f)
                armedTimestampMs = System.currentTimeMillis()
                _isArmed.value = true
                startForeground(NOTIFICATION_ID, buildNotification("Security Guard Armed", "Monitoring movement and charger."))
                accelerometer?.let {
                    sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
                }
                logEvent("GUARD_ARMED", "Anti-Theft Siren Guard armed (sensitivity ${(sensitivity * 100).toInt()}%).", "INFO")
            }
            ACTION_SILENCE -> {
                stopSiren()
                _isAlarmActive.value = false
                logEvent("ALARM_SILENCED", "Alarm silenced after user authentication.", "INFO")
            }
            ACTION_DISARM -> {
                disarmInternal()
                stopSelf()
            }
            else -> {
                if (!_isArmed.value) stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!_isArmed.value || event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        // Give user 3 seconds after arming to set the phone down.
        if (System.currentTimeMillis() - armedTimestampMs < 3000L) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val magnitude = sqrt(x * x + y * y + z * z)
        val delta = kotlin.math.abs(magnitude - SensorManager.GRAVITY_EARTH)

        // Higher sensitivity = lower acceleration delta threshold
        val threshold = 4.8f - (sensitivity * 3.4f) // range ~[1.4 .. 4.1] m/s^2
        if (delta > threshold) {
            triggerAlarm(
                "MOVEMENT_DETECTED",
                "Unexpected movement detected (delta=${"%.2f".format(delta)} m/s²)."
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun triggerAlarm(type: String, description: String) {
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < 4000L) return
        lastTriggerMs = now

        _isAlarmActive.value = true
        playSiren()
        logEvent(type, description, "CRITICAL")
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification("SECURITY ALERT!", description))
    }

    private fun playSiren() {
        try {
            if (activeRingtone?.isPlaying == true) return
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(applicationContext, alarmUri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.play()
            activeRingtone = ringtone
        } catch (_: Exception) {
        }
    }

    private fun stopSiren() {
        try {
            activeRingtone?.stop()
            activeRingtone = null
        } catch (_: Exception) {
        }
    }

    private fun disarmInternal() {
        _isArmed.value = false
        _isAlarmActive.value = false
        stopSiren()
        sensorManager?.unregisterListener(this)
        logEvent("GUARD_DISARMED", "Anti-Theft Siren Guard disarmed.", "INFO")
    }

    private fun logEvent(type: String, description: String, severity: String) {
        scope.launch {
            MaxDatabase.getInstance(applicationContext)
                .securityEventDao()
                .insert(
                    SecurityEventEntity(
                        eventType = type,
                        description = description,
                        severity = severity,
                        photoPath = null,
                        timestampMs = System.currentTimeMillis()
                    )
                )
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MAX Anti-Theft Guard",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        disarmInternal()
        try {
            unregisterReceiver(powerReceiver)
        } catch (_: Exception) {
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_ARM = "com.max.assistant.action.ARM_GUARD"
        const val ACTION_DISARM = "com.max.assistant.action.DISARM_GUARD"
        const val ACTION_SILENCE = "com.max.assistant.action.SILENCE_ALARM"
        const val EXTRA_SENSITIVITY = "extra_sensitivity"
        private const val CHANNEL_ID = "max_antitheft_channel"
        private const val NOTIFICATION_ID = 4103

        private val _isArmed = MutableStateFlow(false)
        val isArmed: StateFlow<Boolean> = _isArmed.asStateFlow()

        private val _isAlarmActive = MutableStateFlow(false)
        val isAlarmActive: StateFlow<Boolean> = _isAlarmActive.asStateFlow()
    }
}
