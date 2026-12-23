package com.max.assistant.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.max.assistant.MainActivity
import com.max.assistant.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Module 9: Floating Home Screen Anime Companion Overlay Service.
 *
 * Uses Android's official SYSTEM_ALERT_WINDOW overlay permission with a visible
 * foreground notification. Supports dragging anywhere, resizing, minimizing,
 * hiding, and tapping to reopen MAX.
 */
class FloatingCompanionService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var sizeDp = 112
    private var isMinimized = false
    private var characterImagePath: String = ""

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                removeOverlay()
                _isShowing.value = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESIZE -> {
                val delta = intent.getIntExtra(EXTRA_SIZE_DELTA_DP, 0)
                sizeDp = (sizeDp + delta).coerceIn(68, 180)
                layoutParams?.let { params ->
                    val px = dpToPx(sizeDp)
                    params.width = px
                    params.height = px
                    rootView?.let { windowManager?.updateViewLayout(it, params) }
                }
                return START_STICKY
            }
            else -> {
                characterImagePath = intent?.getStringExtra(EXTRA_IMAGE_PATH).orEmpty()
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(NOTIFICATION_ID, buildNotification())
                showOrUpdateOverlay()
                _isShowing.value = true
            }
        }
        return START_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOrUpdateOverlay() {
        if (rootView != null) {
            updateAvatarImage(rootView!!)
            return
        }

        val px = dpToPx(sizeDp)
        val container = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC111326"))
                setStroke(dpToPx(2), Color.parseColor("#FF9B5CFF"))
            }
            clipToOutline = true
        }

        val avatar = ImageView(this).apply {
            id = View.generateViewId()
            tag = "avatar"
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        container.addView(avatar)

        val badge = TextView(this).apply {
            text = "MAX"
            textSize = 9f
            setTextColor(Color.WHITE)
            setPadding(12, 3, 12, 3)
            background = GradientDrawable().apply {
                cornerRadius = 18f
                setColor(Color.parseColor("#E67C3AED"))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = 6 }
        }
        container.addView(badge)

        updateAvatarImage(container)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            px,
            px,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 320
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try {
                        windowManager?.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(openIntent)
                    }
                    true
                }
                else -> false
            }
        }

        container.setOnLongClickListener {
            isMinimized = !isMinimized
            val newSize = if (isMinimized) 64 else sizeDp
            params.width = dpToPx(newSize)
            params.height = dpToPx(newSize)
            windowManager?.updateViewLayout(container, params)
            true
        }

        try {
            windowManager?.addView(container, params)
            rootView = container
            layoutParams = params
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun updateAvatarImage(container: View) {
        val imageView = container.findViewWithTag<ImageView>("avatar") ?: return
        if (characterImagePath.isNotBlank()) {
            val bitmap = BitmapFactory.decodeFile(characterImagePath)
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap)
                return
            }
        }
        imageView.setImageResource(R.drawable.max_default_character)
    }

    private fun removeOverlay() {
        rootView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootView = null
    }

    private fun buildNotification(): Notification {
        val openPending = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val hideIntent = Intent(this, FloatingCompanionService::class.java).apply {
            action = ACTION_HIDE
        }
        val hidePending = PendingIntent.getService(
            this,
            1,
            hideIntent,
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("MAX Companion Active")
            .setContentText("Tap to open MAX or Hide to dismiss overlay.")
            .setContentIntent(openPending)
            .addAction(0, "Hide", hidePending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "MAX Floating Companion",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        removeOverlay()
        _isShowing.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW = "com.max.assistant.action.SHOW_COMPANION"
        const val ACTION_HIDE = "com.max.assistant.action.HIDE_COMPANION"
        const val ACTION_RESIZE = "com.max.assistant.action.RESIZE_COMPANION"
        const val EXTRA_IMAGE_PATH = "extra_image_path"
        const val EXTRA_SIZE_DELTA_DP = "extra_size_delta_dp"
        private const val CHANNEL_ID = "max_companion_channel"
        private const val NOTIFICATION_ID = 4104

        private val _isShowing = MutableStateFlow(false)
        val isShowing: StateFlow<Boolean> = _isShowing.asStateFlow()
    }
}
