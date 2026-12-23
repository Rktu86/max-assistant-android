package com.max.assistant.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.max.assistant.BuildConfig

/**
 * Module 13: Privacy and Security Manager.
 *
 * Uses Android Keystore-backed EncryptedSharedPreferences for sensitive secrets
 * (Gemini API key, optional anti-theft PIN hash) and never logs or exports secrets.
 */
class PrivacyManager(context: Context) {

    private val encryptedPrefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        // Fallback only if Keystore is unavailable on a broken emulator image.
        context.getSharedPreferences(PREFS_NAME_FALLBACK, Context.MODE_PRIVATE)
    }

    fun saveGeminiApiKey(apiKey: String) {
        encryptedPrefs.edit().putString(KEY_GEMINI_API_KEY, apiKey.trim()).apply()
    }

    fun getGeminiApiKey(): String {
        val saved = encryptedPrefs.getString(KEY_GEMINI_API_KEY, "") ?: ""
        return saved.ifBlank { BuildConfig.GEMINI_API_KEY_DEFAULT }
    }

    fun hasGeminiApiKey(): Boolean = getGeminiApiKey().isNotBlank()

    fun clearGeminiApiKey() {
        encryptedPrefs.edit().remove(KEY_GEMINI_API_KEY).apply()
    }

    fun saveEmergencyPinHash(pin: String) {
        val hash = sha256(pin.trim())
        encryptedPrefs.edit().putString(KEY_EMERGENCY_PIN_HASH, hash).apply()
    }

    fun verifyEmergencyPin(pin: String): Boolean {
        val stored = encryptedPrefs.getString(KEY_EMERGENCY_PIN_HASH, null) ?: return false
        return stored == sha256(pin.trim())
    }

    fun hasEmergencyPin(): Boolean =
        !encryptedPrefs.getString(KEY_EMERGENCY_PIN_HASH, null).isNullOrBlank()

    fun wipeAllSecrets() {
        encryptedPrefs.edit().clear().apply()
    }

    fun cloudDisclosureSummary(): String {
        return """
            • Local-only by default: preferences, character files, security events, and offline device controls remain on your device.
            • Encrypted secrets: your Gemini API key and emergency PIN hash are stored using Android Keystore (AES-256-GCM).
            • Cloud AI disclosure: when Gemini Live / REST AI is enabled with your API key, your spoken/typed prompt and optional screen context are sent directly to Google's Gemini API over HTTPS/WSS.
            • No hidden recording: microphone, camera, screen capture, and notification reading only activate with explicit Android permissions and visible foreground notifications.
        """.trimIndent()
    }

    private fun sha256(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val PREFS_NAME = "max_encrypted_secrets"
        private const val PREFS_NAME_FALLBACK = "max_secrets_fallback"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_EMERGENCY_PIN_HASH = "emergency_pin_hash"
    }
}
