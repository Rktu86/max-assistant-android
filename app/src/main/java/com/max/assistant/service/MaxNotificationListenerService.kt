package com.max.assistant.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.max.assistant.domain.model.IncomingWhatsAppMessage
import com.max.assistant.whatsapp.WhatsAppAssistant

/**
 * Module 2: Incoming WhatsApp notification reader.
 * Only active after the user explicitly enables Notification Access in Android settings.
 */
class MaxNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val pkg = notification.packageName ?: return
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        val extras = notification.notification?.extras ?: return
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        if (sender.isBlank() || body.isBlank()) return
        // Ignore generic summary notifications
        if (body.contains("new messages", ignoreCase = true) && sender.equals("WhatsApp", true)) return

        WhatsAppAssistant.recordIncomingMessage(
            IncomingWhatsAppMessage(
                sender = sender,
                body = body,
                timestampMs = notification.postTime,
                packageName = pkg
            )
        )
    }
}
