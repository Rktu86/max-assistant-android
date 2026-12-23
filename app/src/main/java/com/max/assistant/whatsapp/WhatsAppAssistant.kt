package com.max.assistant.whatsapp

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.max.assistant.domain.model.IncomingWhatsAppMessage
import com.max.assistant.domain.model.WhatsAppDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URLEncoder

/**
 * Module 2: Full WhatsApp Automation via official Android intents & ContactsContract.
 *
 * Always respects Android permissions and requires user confirmation before launching
 * any outgoing message or call intent. Never bypasses WhatsApp or OS security.
 */
class WhatsAppAssistant(private val context: Context) {

    data class ContactMatch(
        val displayName: String,
        val phoneNumber: String
    )

    fun isWhatsAppInstalled(): Boolean {
        val pm = context.packageManager
        return isPackageInstalled(pm, "com.whatsapp") || isPackageInstalled(pm, "com.whatsapp.w4b")
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean = try {
        pm.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) {
        false
    }

    private fun preferredPackage(): String {
        val pm = context.packageManager
        return when {
            isPackageInstalled(pm, "com.whatsapp") -> "com.whatsapp"
            isPackageInstalled(pm, "com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> "com.whatsapp"
        }
    }

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Looks up matching phone contacts by name. Returns empty list if permission isn't granted.
     */
    fun findContacts(query: String): List<ContactMatch> {
        if (!hasContactsPermission() || query.isBlank()) return emptyList()
        val matches = mutableListOf<ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%${query.trim()}%")
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val seen = mutableSetOf<String>()
                while (cursor.moveToNext() && matches.size < 10) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val normalized = normalizePhone(num)
                    if (name.isNotBlank() && normalized.isNotBlank() && seen.add(normalized)) {
                        matches.add(ContactMatch(name, num))
                    }
                }
            }
        } catch (_: Exception) {
        }
        return matches
    }

    /**
     * Prepares a WhatsApp message draft awaiting explicit confirmation.
     */
    fun prepareDraft(recipientName: String, message: String, isCall: Boolean = false): WhatsAppDraft {
        val contact = findContacts(recipientName).firstOrNull()
        return WhatsAppDraft(
            recipientName = contact?.displayName ?: recipientName,
            phoneNumber = contact?.phoneNumber,
            messageBody = message,
            isCall = isCall
        )
    }

    /**
     * Sends a confirmed draft via official WhatsApp deep link / ACTION_SEND intent.
     */
    fun launchDraft(draft: WhatsAppDraft): Result<String> {
        return try {
            val pkg = preferredPackage()
            if (draft.isCall) {
                val number = draft.phoneNumber?.let { normalizePhone(it) }
                val intent = if (!number.isNullOrBlank()) {
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                } else {
                    context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    } ?: return Result.failure(IllegalStateException("WhatsApp is not installed."))
                }
                context.startActivity(intent)
                return Result.success("Opening call screen for ${draft.recipientName}.")
            }

            val encoded = URLEncoder.encode(draft.messageBody, "UTF-8")
            val phone = draft.phoneNumber?.let { normalizePhone(it) }
            val intent = if (!phone.isNullOrBlank() && isWhatsAppInstalled()) {
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://api.whatsapp.com/send?phone=$phone&text=$encoded")
                ).apply {
                    setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, draft.messageBody)
                    if (isWhatsAppInstalled()) setPackage(pkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            Result.success("WhatsApp opened with your message for ${draft.recipientName}.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() || it == '+' }.removePrefix("+")
        return when {
            digits.length == 10 -> "91$digits" // Default India country code
            else -> digits
        }
    }

    companion object {
        private val _incomingMessages = MutableStateFlow<List<IncomingWhatsAppMessage>>(emptyList())
        val incomingMessages: StateFlow<List<IncomingWhatsAppMessage>> = _incomingMessages.asStateFlow()

        fun recordIncomingMessage(message: IncomingWhatsAppMessage) {
            val current = _incomingMessages.value
            val updated = (listOf(message) + current).take(30)
            _incomingMessages.value = updated
        }

        fun clearIncomingMessages() {
            _incomingMessages.value = emptyList()
        }
    }
}
