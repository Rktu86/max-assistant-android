package com.max.assistant.domain.model

import kotlinx.serialization.Serializable

/**
 * High-level runtime state of MAX AI. Directly drives the Live2D character
 * animation state machine and the dashboard glowing orb / waveform.
 */
enum class AssistantState {
    IDLE,
    WAKE_DETECTED,
    LISTENING,
    PROCESSING,
    SPEAKING,
    HAPPY,
    CONFUSED,
    ERROR
}

/**
 * Facial expressions mapped to Live2D parameter presets and procedural animation.
 */
enum class CharacterExpression(val displayName: String) {
    NEUTRAL("Neutral"),
    HAPPY("Happy"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    SURPRISED("Surprised"),
    CONFUSED("Confused"),
    SPEAKING("Speaking"),
    SLEEPY("Sleepy")
}

/**
 * Supported conversation languages.
 */
enum class MaxLanguage(val code: String, val localeTag: String, val displayName: String) {
    ENGLISH("en", "en-IN", "English"),
    HINDI("hi", "hi-IN", "हिन्दी (Hindi)"),
    HINGLISH("hinglish", "en-IN", "Hinglish")
}

/**
 * Character asset type stored in the user's personal character library.
 */
enum class CharacterType {
    DEFAULT_BUILTIN,
    STATIC_IMAGE,
    LIVE2D_PACKAGE
}

/**
 * Personality presets for the Character Personality Engine.
 */
enum class PersonalityPreset(
    val displayName: String,
    val systemPromptAddon: String,
    val defaultGreetingHi: String,
    val defaultGreetingEn: String
) {
    FRIENDLY(
        displayName = "Friendly Companion",
        systemPromptAddon = "You are warm, cheerful, supportive, and speak like a trusted anime friend.",
        defaultGreetingHi = "Namaste! Main MAX hoon, batao aaj kya madad karoon?",
        defaultGreetingEn = "Hey! I'm MAX, your AI companion. How can I help you today?"
    ),
    PROFESSIONAL(
        displayName = "Focused Pro",
        systemPromptAddon = "You are concise, sharp, structured, and productivity-oriented.",
        defaultGreetingHi = "Ready hoon. Aaj ka task bataiye.",
        defaultGreetingEn = "MAX online and ready. What is the priority?"
    ),
    PLAYFUL(
        displayName = "Playful Anime",
        systemPromptAddon = "You are energetic, witty, expressive, and use gentle anime-style warmth without being childish.",
        defaultGreetingHi = "Bolo Max! Oh, mujhe bulaya? Chalo kuch awesome karte hain!",
        defaultGreetingEn = "Bolo Max activated! Ready for some awesome commands?"
    ),
    CALM(
        displayName = "Calm & Mindful",
        systemPromptAddon = "You are calm, gentle, reassuring, and unhurried.",
        defaultGreetingHi = "Shaant rehkar kaam karte hain. Batao kya chahiye?",
        defaultGreetingEn = "Take a breath—I'm right here whenever you need help."
    )
}

/**
 * Chat transcript entry displayed in the dashboard and AI Conversation screen.
 */
data class ChatMessage(
    val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val language: MaxLanguage = MaxLanguage.HINGLISH,
    val expression: CharacterExpression = CharacterExpression.NEUTRAL,
    val source: String = "local",
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Character library item (built-in MAX, user-uploaded image, or imported Live2D model).
 */
data class CharacterProfile(
    val id: String,
    val name: String,
    val type: CharacterType,
    val assetPath: String, // Empty for built-in drawable resource
    val live2dModelJsonPath: String? = null,
    val scale: Float = 1.0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val isDefault: Boolean = false,
    val hasVerifiedDependencies: Boolean = true,
    val dependencyNotes: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Result of validating a Live2D `.model3.json` package before import.
 */
data class Live2DValidationResult(
    val isValid: Boolean,
    val modelName: String,
    val modelJsonPath: String,
    val moc3Path: String?,
    val textures: List<String>,
    val motions: List<String>,
    val expressions: List<String>,
    val physicsPath: String?,
    val missingFiles: List<String>
)

/**
 * WhatsApp message draft awaiting explicit user confirmation before sending.
 */
data class WhatsAppDraft(
    val recipientName: String,
    val phoneNumber: String?,
    val messageBody: String,
    val isCall: Boolean = false,
    val isVoiceNote: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Incoming WhatsApp notification captured (with explicit NotificationListener permission).
 */
data class IncomingWhatsAppMessage(
    val sender: String,
    val body: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val packageName: String = "com.whatsapp"
)

/**
 * Hardware/device snapshot shown on Dashboard and Device Controls screen.
 */
data class DeviceStatus(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val isTorchOn: Boolean = false,
    val mediaVolumePercent: Int = 50,
    val brightnessPercent: Int = 60,
    val isWifiEnabled: Boolean = false,
    val isBluetoothEnabled: Boolean = false
)

/**
 * Anti-theft security event saved locally in Room.
 */
data class SecurityEvent(
    val id: Long = 0,
    val eventType: String,
    val description: String,
    val severity: String = "HIGH",
    val photoPath: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Structured intent produced by the Intelligent Command Engine.
 */
@Serializable
sealed class MaxCommand {
    @Serializable
    data class OpenApp(val appQuery: String) : MaxCommand()

    @Serializable
    data class ToggleTorch(val enable: Boolean) : MaxCommand()

    @Serializable
    data object OpenWifiSettings : MaxCommand()

    @Serializable
    data object OpenBluetoothSettings : MaxCommand()

    @Serializable
    data class SetVolume(val percent: Int) : MaxCommand()

    @Serializable
    data class SetBrightness(val percent: Int) : MaxCommand()

    @Serializable
    data object QueryBattery : MaxCommand()

    @Serializable
    data class SetAlarm(val hour24: Int, val minute: Int, val label: String) : MaxCommand()

    @Serializable
    data class OpenSystemSettings(val section: String = "general") : MaxCommand()

    @Serializable
    data class SendWhatsApp(val recipient: String, val message: String) : MaxCommand()

    @Serializable
    data class CallWhatsApp(val recipient: String) : MaxCommand()

    @Serializable
    data object ReadWhatsAppNotifications : MaxCommand()

    @Serializable
    data class CompanionVisibility(val action: String) : MaxCommand() // show, hide, smaller, larger, home

    @Serializable
    data object ToggleSecurityGuard : MaxCommand()

    @Serializable
    data object ReadScreenContent : MaxCommand()

    @Serializable
    data class ScrollScreen(val direction: String) : MaxCommand()

    @Serializable
    data object ExplainScreen : MaxCommand()

    @Serializable
    data object CancelConversation : MaxCommand()

    @Serializable
    data class GeneralChat(val prompt: String) : MaxCommand()
}

/**
 * Output of running a command through the router (response text, expression, optional pending confirmation).
 */
data class CommandExecutionResult(
    val spokenReply: String,
    val expression: CharacterExpression,
    val language: MaxLanguage,
    val executedLocally: Boolean,
    val pendingWhatsAppDraft: WhatsAppDraft? = null,
    val needsPermission: String? = null,
    val source: String = "command-router"
)
