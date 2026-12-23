package com.max.assistant.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.max.assistant.MaxApplication
import com.max.assistant.ai.PersonalityEngine
import com.max.assistant.command.CommandRouter
import com.max.assistant.data.local.ConversationMessageEntity
import com.max.assistant.data.local.SecurityEventEntity
import com.max.assistant.data.preferences.MaxSettings
import com.max.assistant.domain.model.AssistantState
import com.max.assistant.domain.model.CharacterExpression
import com.max.assistant.domain.model.CharacterProfile
import com.max.assistant.domain.model.ChatMessage
import com.max.assistant.domain.model.DeviceStatus
import com.max.assistant.domain.model.IncomingWhatsAppMessage
import com.max.assistant.domain.model.MaxLanguage
import com.max.assistant.domain.model.PersonalityPreset
import com.max.assistant.domain.model.SecurityEvent
import com.max.assistant.domain.model.WhatsAppDraft
import com.max.assistant.service.AntiTheftService
import com.max.assistant.service.FloatingCompanionService
import com.max.assistant.service.WakeWordForegroundService
import com.max.assistant.vision.ScreenVisionEngine
import com.max.assistant.voice.WakeWordDetector
import com.max.assistant.whatsapp.WhatsAppAssistant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shared ViewModel orchestrating all 16 MAX modules reactively via StateFlow.
 */
class MaxViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MaxApplication
    private val db = app.database
    private val prefs = app.preferences
    private val voice = app.voiceEngine
    private val deviceController = app.deviceController
    private val whatsApp = app.whatsAppAssistant
    private val screenVision = app.screenVisionEngine
    private val characterManager = app.characterUploadManager
    val privacyManager = app.privacyManager

    val settings: StateFlow<MaxSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, MaxSettings())

    val characters: StateFlow<List<CharacterProfile>> = characterManager.charactersFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeCharacter: StateFlow<CharacterProfile?> = characters
        .map { list -> list.firstOrNull { it.isDefault } ?: list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val messages: StateFlow<List<ChatMessage>> = db.conversationDao().observeMessages(200)
        .map { entities ->
            entities.map {
                ChatMessage(
                    id = it.id,
                    isUser = it.isUser,
                    text = it.text,
                    language = MaxLanguage.entries.find { lang -> lang.code == it.languageCode }
                        ?: MaxLanguage.HINGLISH,
                    expression = CharacterExpression.entries.find { ex -> ex.name == it.expression }
                        ?: CharacterExpression.NEUTRAL,
                    source = it.source,
                    timestampMs = it.timestampMs
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val securityEvents: StateFlow<List<SecurityEvent>> = db.securityEventDao().observeEvents(100)
        .map { list ->
            list.map {
                SecurityEvent(
                    id = it.id,
                    eventType = it.eventType,
                    description = it.description,
                    severity = it.severity,
                    photoPath = it.photoPath,
                    timestampMs = it.timestampMs
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val incomingWhatsApp: StateFlow<List<IncomingWhatsAppMessage>> = WhatsAppAssistant.incomingMessages
    val isGuardArmed: StateFlow<Boolean> = AntiTheftService.isArmed
    val isAlarmActive: StateFlow<Boolean> = AntiTheftService.isAlarmActive
    val isCompanionShowing: StateFlow<Boolean> = FloatingCompanionService.isShowing
    val audioLevel: StateFlow<Float> = voice.audioLevel
    val partialTranscript: StateFlow<String> = voice.partialTranscript

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _expression = MutableStateFlow(CharacterExpression.NEUTRAL)
    val expression: StateFlow<CharacterExpression> = _expression.asStateFlow()

    private val _deviceStatus = MutableStateFlow(DeviceStatus())
    val deviceStatus: StateFlow<DeviceStatus> = _deviceStatus.asStateFlow()

    private val _pendingWhatsAppDraft = MutableStateFlow<WhatsAppDraft?>(null)
    val pendingWhatsAppDraft: StateFlow<WhatsAppDraft?> = _pendingWhatsAppDraft.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _screenSnapshot = MutableStateFlow<ScreenVisionEngine.ScreenSnapshot?>(null)
    val screenSnapshot: StateFlow<ScreenVisionEngine.ScreenSnapshot?> = _screenSnapshot.asStateFlow()

    private val _ocrResult = MutableStateFlow("")
    val ocrResult: StateFlow<String> = _ocrResult.asStateFlow()

    private val router = CommandRouter(
        deviceController = deviceController,
        whatsAppAssistant = whatsApp,
        screenVisionEngine = screenVision,
        geminiAiClient = app.geminiAiClient,
        privacyManager = privacyManager,
        onCompanionAction = { action -> handleCompanionVoiceAction(action) },
        onToggleSecurityGuard = { toggleSecurityGuard() },
        onCancelConversation = { stopVoiceInteraction() }
    )

    init {
        viewModelScope.launch {
            characterManager.ensureDefaultCharacterSeeded()
            refreshDeviceStatus()
            val existing = db.conversationDao().getRecentMessages(1)
            if (existing.isEmpty()) {
                val greeting = settings.value.personality.defaultGreetingHi
                saveMessage(isUser = false, text = greeting, language = MaxLanguage.HINGLISH, expression = CharacterExpression.HAPPY, source = "greeting")
            }
        }
        voice.setOnSpeechFinishedListener {
            _assistantState.value = AssistantState.IDLE
            if (settings.value.continuousConversation) {
                startVoiceCapture()
            }
        }
    }

    fun refreshDeviceStatus() {
        _deviceStatus.value = deviceController.getDeviceStatus()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun startVoiceCapture() {
        _assistantState.value = AssistantState.LISTENING
        _expression.value = CharacterExpression.LISTENING
        voice.startListening(
            language = settings.value.language,
            onResult = { transcript ->
                val wake = WakeWordDetector.detect(transcript)
                if (wake.detected) {
                    _assistantState.value = AssistantState.WAKE_DETECTED
                    if (wake.trailingCommand.isNotBlank()) {
                        submitUserPrompt(wake.trailingCommand)
                    } else {
                        val reply = if (settings.value.language == MaxLanguage.ENGLISH) {
                            "Yes! I'm listening."
                        } else {
                            "Haan, bolo! Main sun raha hoon."
                        }
                        respond(reply, CharacterExpression.HAPPY, settings.value.language, "wake-word")
                    }
                } else {
                    submitUserPrompt(transcript)
                }
            },
            onError = { err ->
                _assistantState.value = AssistantState.CONFUSED
                _expression.value = CharacterExpression.CONFUSED
                _statusMessage.value = err
            }
        )
    }

    fun stopVoiceInteraction() {
        voice.stopListening()
        voice.stopSpeaking()
        _assistantState.value = AssistantState.IDLE
        _expression.value = CharacterExpression.NEUTRAL
    }

    fun submitUserPrompt(rawPrompt: String) {
        val text = rawPrompt.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            _assistantState.value = AssistantState.PROCESSING
            _expression.value = CharacterExpression.THINKING
            val currentSettings = settings.first()
            saveMessage(isUser = true, text = text, language = currentSettings.language, expression = CharacterExpression.NEUTRAL, source = "user")

            val result = router.process(
                input = text,
                settings = currentSettings,
                recentHistory = messages.value
            )

            refreshDeviceStatus()
            _pendingWhatsAppDraft.value = result.pendingWhatsAppDraft
            respond(result.spokenReply, result.expression, result.language, result.source)
        }
    }

    private fun respond(
        text: String,
        expression: CharacterExpression,
        language: MaxLanguage,
        source: String
    ) {
        viewModelScope.launch {
            _expression.value = expression
            _assistantState.value = AssistantState.SPEAKING
            saveMessage(isUser = false, text = text, language = language, expression = expression, source = source)
            val s = settings.value
            voice.speak(text, language, rate = s.speechRate, pitch = s.speechPitch)
        }
    }

    private suspend fun saveMessage(
        isUser: Boolean,
        text: String,
        language: MaxLanguage,
        expression: CharacterExpression,
        source: String
    ) {
        if (!settings.value.saveConversationHistory && source != "greeting") return
        db.conversationDao().insert(
            ConversationMessageEntity(
                isUser = isUser,
                text = text,
                languageCode = language.code,
                expression = expression.name,
                source = source,
                timestampMs = System.currentTimeMillis()
            )
        )
    }

    fun clearConversationHistory() {
        viewModelScope.launch {
            db.conversationDao().clearAll()
            _statusMessage.value = "Conversation history cleared."
        }
    }

    // ---- WhatsApp Draft & Contacts ----
    fun prepareWhatsAppDraft(recipient: String, message: String, isCall: Boolean = false) {
        val draft = whatsApp.prepareDraft(recipient, message, isCall)
        _pendingWhatsAppDraft.value = draft
    }

    fun confirmAndSendDraft() {
        val draft = _pendingWhatsAppDraft.value ?: return
        val res = whatsApp.launchDraft(draft)
        res.fold(
            onSuccess = { msg ->
                _statusMessage.value = msg
                _expression.value = CharacterExpression.HAPPY
                _pendingWhatsAppDraft.value = null
            },
            onFailure = { err ->
                _statusMessage.value = err.message ?: "Could not open WhatsApp."
                _expression.value = CharacterExpression.CONFUSED
            }
        )
    }

    fun dismissDraft() {
        _pendingWhatsAppDraft.value = null
    }

    fun readLatestWhatsAppAloud() {
        val latest = incomingWhatsApp.value.firstOrNull()
        if (latest == null) {
            _statusMessage.value = "No incoming WhatsApp messages yet. Enable Notification Access."
            return
        }
        respond("WhatsApp message from ${latest.sender}: ${latest.body}", CharacterExpression.SPEAKING, settings.value.language, "whatsapp-reader")
    }

    // ---- Hardware Controls ----
    fun toggleTorch(enable: Boolean) {
        deviceController.setTorch(enable).onFailure {
            _statusMessage.value = it.message ?: "Flashlight unavailable."
        }
        refreshDeviceStatus()
    }

    fun setVolumePercent(percent: Int) {
        deviceController.setMediaVolumePercent(percent)
        refreshDeviceStatus()
    }

    fun setBrightnessPercent(percent: Int) {
        deviceController.setBrightnessPercent(percent).onFailure {
            _statusMessage.value = it.message
        }
        refreshDeviceStatus()
    }

    fun openWifiSettings() = deviceController.openWifiSettings()
    fun openBluetoothSettings() = deviceController.openBluetoothSettings()
    fun openSystemSettings(section: String = "general") = deviceController.openSystemSettings(section)
    fun launchApp(name: String) {
        deviceController.launchAppByName(name).onFailure { _statusMessage.value = it.message }
    }

    fun setAlarm(hour24: Int, minute: Int, label: String = "MAX Alarm") {
        deviceController.setAlarm(hour24, minute, label).onSuccess {
            _statusMessage.value = "Alarm intent opened for $it."
        }.onFailure {
            _statusMessage.value = it.message
        }
    }

    // ---- Anti-Theft Guard ----
    fun toggleSecurityGuard() {
        val intent = Intent(app, AntiTheftService::class.java)
        if (isGuardArmed.value) {
            intent.action = AntiTheftService.ACTION_DISARM
            app.startService(intent)
        } else {
            intent.action = AntiTheftService.ACTION_ARM
            intent.putExtra(AntiTheftService.EXTRA_SENSITIVITY, settings.value.antiTheftSensitivity)
            startFgService(intent)
        }
    }

    fun silenceSecurityAlarm() {
        val intent = Intent(app, AntiTheftService::class.java).apply {
            action = AntiTheftService.ACTION_SILENCE
        }
        app.startService(intent)
    }

    fun clearSecurityHistory() {
        viewModelScope.launch {
            db.securityEventDao().clearAll()
            _statusMessage.value = "Security event history cleared."
        }
    }

    fun updateAntiTheftSensitivity(value: Float) {
        viewModelScope.launch { prefs.setAntiTheftSensitivity(value) }
    }

    // ---- Screen Vision & OCR ----
    fun captureScreenText() {
        val snapshot = screenVision.captureAccessibilitySnapshot()
        _screenSnapshot.value = snapshot
        if (snapshot == null) {
            _statusMessage.value = "Enable MAX Screen Vision in Accessibility Settings first."
        } else {
            _ocrResult.value = snapshot.visibleText
        }
    }

    fun scrollScreen(direction: String) {
        if (!screenVision.scrollScreen(direction)) {
            _statusMessage.value = "Accessibility Service is required for scrolling."
        }
    }

    fun runOcrOnImage(uri: Uri) {
        viewModelScope.launch {
            screenVision.recognizeTextFromUri(uri).fold(
                onSuccess = { text ->
                    _ocrResult.value = text.ifBlank { "No text detected in the selected image." }
                },
                onFailure = {
                    _statusMessage.value = "OCR failed: ${it.message}"
                }
            )
        }
    }

    fun summarizeOcrText() {
        val text = _ocrResult.value.trim()
        if (text.isBlank()) {
            _statusMessage.value = "Capture screen or run OCR on an image first."
            return
        }
        submitUserPrompt("Summarize this screen text briefly: ${text.take(1500)}")
    }

    // ---- Character Upload & Live2D Library ----
    fun importCharacterImage(uri: Uri, name: String) {
        viewModelScope.launch {
            characterManager.importStaticImage(uri, name).fold(
                onSuccess = {
                    characterManager.setDefault(it.id)
                    _statusMessage.value = "Imported '${it.name}' and set as active companion."
                },
                onFailure = { _statusMessage.value = "Import failed: ${it.message}" }
            )
        }
    }

    fun importLive2DModel(uri: Uri, name: String) {
        viewModelScope.launch {
            characterManager.importLive2DModelJson(uri, name).fold(
                onSuccess = {
                    _statusMessage.value = it.dependencyNotes
                },
                onFailure = { _statusMessage.value = "Live2D import failed: ${it.message}" }
            )
        }
    }

    fun setDefaultCharacter(id: String) {
        viewModelScope.launch {
            characterManager.setDefault(id)
            _statusMessage.value = "Active character updated."
        }
    }

    fun updateCharacterTransform(id: String, scale: Float, offsetX: Float, offsetY: Float) {
        viewModelScope.launch { characterManager.updateTransform(id, scale, offsetX, offsetY) }
    }

    fun deleteCharacter(profile: CharacterProfile) {
        viewModelScope.launch {
            characterManager.deleteCharacter(profile)
            _statusMessage.value = "Deleted '${profile.name}'."
        }
    }

    // ---- Floating Companion Overlay ----
    fun toggleFloatingCompanion() {
        if (!Settings.canDrawOverlays(app)) {
            _statusMessage.value = "Grant 'Display over other apps' permission to show MAX floating."
            deviceController.openSystemSettings("overlay")
            return
        }
        val intent = Intent(app, FloatingCompanionService::class.java)
        if (isCompanionShowing.value) {
            intent.action = FloatingCompanionService.ACTION_HIDE
            app.startService(intent)
        } else {
            intent.action = FloatingCompanionService.ACTION_SHOW
            intent.putExtra(FloatingCompanionService.EXTRA_IMAGE_PATH, activeCharacter.value?.assetPath.orEmpty())
            startFgService(intent)
        }
    }

    private fun handleCompanionVoiceAction(action: String) {
        when (action) {
            "hide" -> app.startService(Intent(app, FloatingCompanionService::class.java).apply {
                this.action = FloatingCompanionService.ACTION_HIDE
            })
            "show", "home" -> if (!isCompanionShowing.value) toggleFloatingCompanion()
            "smaller" -> app.startService(Intent(app, FloatingCompanionService::class.java).apply {
                this.action = FloatingCompanionService.ACTION_RESIZE
                putExtra(FloatingCompanionService.EXTRA_SIZE_DELTA_DP, -20)
            })
            "larger" -> app.startService(Intent(app, FloatingCompanionService::class.java).apply {
                this.action = FloatingCompanionService.ACTION_RESIZE
                putExtra(FloatingCompanionService.EXTRA_SIZE_DELTA_DP, 20)
            })
        }
    }

    // ---- Settings & Personality ----
    fun setLanguage(lang: MaxLanguage) = viewModelScope.launch { prefs.setLanguage(lang) }
    fun setPersonality(preset: PersonalityPreset) = viewModelScope.launch { prefs.setPersonality(preset) }
    fun setSpeechRate(rate: Float) = viewModelScope.launch { prefs.setSpeechRate(rate) }
    fun setSpeechPitch(pitch: Float) = viewModelScope.launch { prefs.setSpeechPitch(pitch) }
    fun setContinuousConversation(enabled: Boolean) = viewModelScope.launch { prefs.setContinuousConversation(enabled) }
    fun setSaveHistory(enabled: Boolean) = viewModelScope.launch { prefs.setSaveConversationHistory(enabled) }
    fun setAllowCloudAi(enabled: Boolean) = viewModelScope.launch { prefs.setAllowCloudAi(enabled) }
    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setWakeWordEnabled(enabled)
            val intent = Intent(app, WakeWordForegroundService::class.java)
            if (enabled) {
                startFgService(intent)
            } else {
                intent.action = WakeWordForegroundService.ACTION_STOP
                app.startService(intent)
            }
        }
    }

    fun triggerExpressionPreview(expression: CharacterExpression) {
        _expression.value = expression
        _assistantState.value = when (expression) {
            CharacterExpression.HAPPY -> AssistantState.HAPPY
            CharacterExpression.LISTENING -> AssistantState.LISTENING
            CharacterExpression.THINKING -> AssistantState.PROCESSING
            CharacterExpression.SPEAKING -> AssistantState.SPEAKING
            CharacterExpression.CONFUSED -> AssistantState.CONFUSED
            CharacterExpression.SURPRISED -> AssistantState.WAKE_DETECTED
            else -> AssistantState.IDLE
        }
    }

    private fun startFgService(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(intent)
        } else {
            app.startService(intent)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voice.stopListening()
    }
}
