package com.max.assistant.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.max.assistant.domain.model.MaxLanguage
import com.max.assistant.domain.model.PersonalityPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.maxDataStore: DataStore<Preferences> by preferencesDataStore(name = "max_preferences")

data class MaxSettings(
    val language: MaxLanguage = MaxLanguage.HINGLISH,
    val personality: PersonalityPreset = PersonalityPreset.FRIENDLY,
    val customGreeting: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.05f,
    val continuousConversation: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val saveConversationHistory: Boolean = true,
    val allowCloudAi: Boolean = true,
    val allowWhatsAppAutoRead: Boolean = false,
    val antiTheftArmed: Boolean = false,
    val antiTheftSensitivity: Float = 0.65f,
    val antiTheftAlarmVolume: Int = 100,
    val antiTheftCaptureConsent: Boolean = false,
    val floatingCompanionEnabled: Boolean = false,
    val floatingCompanionScale: Float = 1.0f,
    val floatingCompanionOpacity: Float = 0.96f,
    val floatingPosX: Int = 40,
    val floatingPosY: Int = 260
)

class MaxPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val PERSONALITY = stringPreferencesKey("personality")
        val CUSTOM_GREETING = stringPreferencesKey("custom_greeting")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val CONTINUOUS_CONVERSATION = booleanPreferencesKey("continuous_conversation")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val SAVE_CONVERSATION_HISTORY = booleanPreferencesKey("save_conversation_history")
        val ALLOW_CLOUD_AI = booleanPreferencesKey("allow_cloud_ai")
        val ALLOW_WHATSAPP_AUTO_READ = booleanPreferencesKey("allow_whatsapp_auto_read")
        val ANTI_THEFT_ARMED = booleanPreferencesKey("anti_theft_armed")
        val ANTI_THEFT_SENSITIVITY = floatPreferencesKey("anti_theft_sensitivity")
        val ANTI_THEFT_ALARM_VOLUME = intPreferencesKey("anti_theft_alarm_volume")
        val ANTI_THEFT_CAPTURE_CONSENT = booleanPreferencesKey("anti_theft_capture_consent")
        val FLOATING_ENABLED = booleanPreferencesKey("floating_enabled")
        val FLOATING_SCALE = floatPreferencesKey("floating_scale")
        val FLOATING_OPACITY = floatPreferencesKey("floating_opacity")
        val FLOATING_POS_X = intPreferencesKey("floating_pos_x")
        val FLOATING_POS_Y = intPreferencesKey("floating_pos_y")
    }

    val settingsFlow: Flow<MaxSettings> = context.maxDataStore.data.map { prefs ->
        val language = MaxLanguage.entries.find { it.code == prefs[Keys.LANGUAGE] }
            ?: MaxLanguage.HINGLISH
        val personality = PersonalityPreset.entries.find { it.name == prefs[Keys.PERSONALITY] }
            ?: PersonalityPreset.FRIENDLY

        MaxSettings(
            language = language,
            personality = personality,
            customGreeting = prefs[Keys.CUSTOM_GREETING] ?: "",
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.05f,
            continuousConversation = prefs[Keys.CONTINUOUS_CONVERSATION] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            saveConversationHistory = prefs[Keys.SAVE_CONVERSATION_HISTORY] ?: true,
            allowCloudAi = prefs[Keys.ALLOW_CLOUD_AI] ?: true,
            allowWhatsAppAutoRead = prefs[Keys.ALLOW_WHATSAPP_AUTO_READ] ?: false,
            antiTheftArmed = prefs[Keys.ANTI_THEFT_ARMED] ?: false,
            antiTheftSensitivity = prefs[Keys.ANTI_THEFT_SENSITIVITY] ?: 0.65f,
            antiTheftAlarmVolume = prefs[Keys.ANTI_THEFT_ALARM_VOLUME] ?: 100,
            antiTheftCaptureConsent = prefs[Keys.ANTI_THEFT_CAPTURE_CONSENT] ?: false,
            floatingCompanionEnabled = prefs[Keys.FLOATING_ENABLED] ?: false,
            floatingCompanionScale = prefs[Keys.FLOATING_SCALE] ?: 1.0f,
            floatingCompanionOpacity = prefs[Keys.FLOATING_OPACITY] ?: 0.96f,
            floatingPosX = prefs[Keys.FLOATING_POS_X] ?: 40,
            floatingPosY = prefs[Keys.FLOATING_POS_Y] ?: 260
        )
    }

    suspend fun setLanguage(language: MaxLanguage) = edit { it[Keys.LANGUAGE] = language.code }
    suspend fun setPersonality(preset: PersonalityPreset) = edit { it[Keys.PERSONALITY] = preset.name }
    suspend fun setCustomGreeting(greeting: String) = edit { it[Keys.CUSTOM_GREETING] = greeting.take(160) }
    suspend fun setSpeechRate(rate: Float) = edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f) }
    suspend fun setSpeechPitch(pitch: Float) = edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.6f, 1.6f) }
    suspend fun setContinuousConversation(enabled: Boolean) = edit { it[Keys.CONTINUOUS_CONVERSATION] = enabled }
    suspend fun setWakeWordEnabled(enabled: Boolean) = edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    suspend fun setSaveConversationHistory(enabled: Boolean) = edit { it[Keys.SAVE_CONVERSATION_HISTORY] = enabled }
    suspend fun setAllowCloudAi(enabled: Boolean) = edit { it[Keys.ALLOW_CLOUD_AI] = enabled }
    suspend fun setAllowWhatsAppAutoRead(enabled: Boolean) = edit { it[Keys.ALLOW_WHATSAPP_AUTO_READ] = enabled }
    suspend fun setAntiTheftArmed(armed: Boolean) = edit { it[Keys.ANTI_THEFT_ARMED] = armed }
    suspend fun setAntiTheftSensitivity(value: Float) = edit { it[Keys.ANTI_THEFT_SENSITIVITY] = value.coerceIn(0.2f, 1.0f) }
    suspend fun setAntiTheftAlarmVolume(percent: Int) = edit { it[Keys.ANTI_THEFT_ALARM_VOLUME] = percent.coerceIn(10, 100) }
    suspend fun setAntiTheftCaptureConsent(granted: Boolean) = edit { it[Keys.ANTI_THEFT_CAPTURE_CONSENT] = granted }
    suspend fun setFloatingEnabled(enabled: Boolean) = edit { it[Keys.FLOATING_ENABLED] = enabled }
    suspend fun setFloatingScale(scale: Float) = edit { it[Keys.FLOATING_SCALE] = scale.coerceIn(0.55f, 1.65f) }
    suspend fun setFloatingOpacity(opacity: Float) = edit { it[Keys.FLOATING_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    suspend fun setFloatingPosition(x: Int, y: Int) = edit {
        it[Keys.FLOATING_POS_X] = x
        it[Keys.FLOATING_POS_Y] = y
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.maxDataStore.edit(block)
    }
}
