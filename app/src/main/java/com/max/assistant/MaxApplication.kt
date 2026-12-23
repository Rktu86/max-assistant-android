package com.max.assistant

import android.app.Application
import com.max.assistant.ai.GeminiAiClient
import com.max.assistant.character.CharacterUploadManager
import com.max.assistant.data.local.MaxDatabase
import com.max.assistant.data.preferences.MaxPreferences
import com.max.assistant.hardware.DeviceController
import com.max.assistant.security.PrivacyManager
import com.max.assistant.vision.ScreenVisionEngine
import com.max.assistant.voice.MaxVoiceEngine
import com.max.assistant.whatsapp.WhatsAppAssistant

/**
 * Lightweight dependency container providing modular singletons across
 * the UI, ViewModels, and Android services.
 */
class MaxApplication : Application() {

    lateinit var database: MaxDatabase
        private set
    lateinit var preferences: MaxPreferences
        private set
    lateinit var privacyManager: PrivacyManager
        private set
    lateinit var voiceEngine: MaxVoiceEngine
        private set
    lateinit var geminiAiClient: GeminiAiClient
        private set
    lateinit var deviceController: DeviceController
        private set
    lateinit var whatsAppAssistant: WhatsAppAssistant
        private set
    lateinit var screenVisionEngine: ScreenVisionEngine
        private set
    lateinit var characterUploadManager: CharacterUploadManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = MaxDatabase.getInstance(this)
        preferences = MaxPreferences(this)
        privacyManager = PrivacyManager(this)
        voiceEngine = MaxVoiceEngine(this)
        geminiAiClient = GeminiAiClient()
        deviceController = DeviceController(this)
        whatsAppAssistant = WhatsAppAssistant(this)
        screenVisionEngine = ScreenVisionEngine(this)
        characterUploadManager = CharacterUploadManager(this, database.characterDao())
    }
}
