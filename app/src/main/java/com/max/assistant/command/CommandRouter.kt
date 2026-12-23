package com.max.assistant.command

import com.max.assistant.ai.GeminiAiClient
import com.max.assistant.ai.PersonalityEngine
import com.max.assistant.data.preferences.MaxSettings
import com.max.assistant.domain.model.CharacterExpression
import com.max.assistant.domain.model.ChatMessage
import com.max.assistant.domain.model.CommandExecutionResult
import com.max.assistant.domain.model.MaxCommand
import com.max.assistant.domain.model.MaxLanguage
import com.max.assistant.hardware.DeviceController
import com.max.assistant.security.PrivacyManager
import com.max.assistant.vision.ScreenVisionEngine
import com.max.assistant.whatsapp.WhatsAppAssistant
import java.util.Locale

/**
 * Module 12: Centralized Intelligent Command Router.
 *
 * Processing pipeline:
 * 1. Receive text / transcript
 * 2. Detect language (English, Hindi, Hinglish)
 * 3. Parse intent
 * 4. Validate permissions & safety
 * 5. Execute local Android action or prepare confirmation draft
 * 6. Fallback to Gemini AI (when enabled + key set) or offline PersonalityEngine
 * 7. Return spoken reply + matching Live2D CharacterExpression
 */
class CommandRouter(
    private val deviceController: DeviceController,
    private val whatsAppAssistant: WhatsAppAssistant,
    private val screenVisionEngine: ScreenVisionEngine,
    private val geminiAiClient: GeminiAiClient,
    private val privacyManager: PrivacyManager,
    private val onCompanionAction: (String) -> Unit,
    private val onToggleSecurityGuard: () -> Unit,
    private val onCancelConversation: () -> Unit
) {
    suspend fun process(
        input: String,
        settings: MaxSettings,
        recentHistory: List<ChatMessage>
    ): CommandExecutionResult {
        val language = IntentParser.detectLanguage(input, fallback = settings.language)
        val command = IntentParser.parse(input)

        return when (command) {
            is MaxCommand.CancelConversation -> {
                onCancelConversation()
                CommandExecutionResult(
                    spokenReply = if (language == MaxLanguage.ENGLISH) "Okay, paused." else "Theek hai, ruk gaya.",
                    expression = CharacterExpression.NEUTRAL,
                    language = language,
                    executedLocally = true
                )
            }

            is MaxCommand.ToggleTorch -> {
                val res = deviceController.setTorch(command.enable)
                res.fold(
                    onSuccess = { enabled ->
                        val reply = when {
                            enabled && language == MaxLanguage.ENGLISH -> "Flashlight turned on."
                            !enabled && language == MaxLanguage.ENGLISH -> "Flashlight turned off."
                            enabled -> "Torch on kar diya hai!"
                            else -> "Torch band kar diya hai."
                        }
                        CommandExecutionResult(reply, CharacterExpression.HAPPY, language, true)
                    },
                    onFailure = { err ->
                        CommandExecutionResult(
                            "Could not toggle flashlight: ${err.message}",
                            CharacterExpression.CONFUSED,
                            language,
                            true
                        )
                    }
                )
            }

            is MaxCommand.OpenWifiSettings -> {
                deviceController.openWifiSettings()
                CommandExecutionResult(
                    if (language == MaxLanguage.ENGLISH) "Opening Wi-Fi settings." else "Wi-Fi settings khol raha hoon.",
                    CharacterExpression.HAPPY,
                    language,
                    true
                )
            }

            is MaxCommand.OpenBluetoothSettings -> {
                deviceController.openBluetoothSettings()
                CommandExecutionResult(
                    if (language == MaxLanguage.ENGLISH) "Opening Bluetooth settings." else "Bluetooth settings khol raha hoon.",
                    CharacterExpression.HAPPY,
                    language,
                    true
                )
            }

            is MaxCommand.SetVolume -> {
                val applied = deviceController.setMediaVolumePercent(command.percent)
                CommandExecutionResult(
                    if (language == MaxLanguage.ENGLISH) "Media volume set to $applied%." else "Volume $applied% par set kar diya.",
                    CharacterExpression.HAPPY,
                    language,
                    true
                )
            }

            is MaxCommand.SetBrightness -> {
                val res = deviceController.setBrightnessPercent(command.percent)
                res.fold(
                    onSuccess = { applied ->
                        CommandExecutionResult(
                            if (language == MaxLanguage.ENGLISH) "Brightness set to $applied%." else "Brightness $applied% kar diya.",
                            CharacterExpression.HAPPY,
                            language,
                            true
                        )
                    },
                    onFailure = { err ->
                        CommandExecutionResult(
                            err.message ?: "Modify system settings permission needed.",
                            CharacterExpression.CONFUSED,
                            language,
                            true,
                            needsPermission = "WRITE_SETTINGS"
                        )
                    }
                )
            }

            is MaxCommand.QueryBattery -> {
                val (percent, charging) = deviceController.readBattery()
                val reply = when {
                    language == MaxLanguage.ENGLISH && charging -> "Battery is at $percent% and charging."
                    language == MaxLanguage.ENGLISH -> "Battery is at $percent%."
                    charging -> "Abhi battery $percent% hai aur phone charge ho raha hai."
                    else -> "Abhi battery $percent% hai."
                }
                CommandExecutionResult(reply, CharacterExpression.HAPPY, language, true)
            }

            is MaxCommand.SetAlarm -> {
                val res = deviceController.setAlarm(command.hour24, command.minute, command.label)
                val formatted = String.format(Locale.ROOT, "%02d:%02d", command.hour24, command.minute)
                res.fold(
                    onSuccess = {
                        CommandExecutionResult(
                            if (language == MaxLanguage.ENGLISH) "Setting an alarm for $formatted." else "$formatted ka alarm laga raha hoon!",
                            CharacterExpression.HAPPY,
                            language,
                            true
                        )
                    },
                    onFailure = {
                        CommandExecutionResult(
                            "Could not open alarm app.",
                            CharacterExpression.CONFUSED,
                            language,
                            true
                        )
                    }
                )
            }

            is MaxCommand.OpenSystemSettings -> {
                deviceController.openSystemSettings(command.section)
                CommandExecutionResult(
                    if (language == MaxLanguage.ENGLISH) "Opening system settings." else "Settings khol raha hoon.",
                    CharacterExpression.HAPPY,
                    language,
                    true
                )
            }

            is MaxCommand.OpenApp -> {
                val res = deviceController.launchAppByName(command.appQuery)
                res.fold(
                    onSuccess = { appName ->
                        CommandExecutionResult(
                            if (language == MaxLanguage.ENGLISH) "Opening $appName." else "$appName open kar raha hoon!",
                            CharacterExpression.HAPPY,
                            language,
                            true
                        )
                    },
                    onFailure = {
                        CommandExecutionResult(
                            if (language == MaxLanguage.ENGLISH) "I couldn't find ${command.appQuery} on your phone." else "Mujhe phone mein ${command.appQuery} nahi mila.",
                            CharacterExpression.CONFUSED,
                            language,
                            true
                        )
                    }
                )
            }

            is MaxCommand.SendWhatsApp -> {
                val draft = whatsAppAssistant.prepareDraft(command.recipient, command.message)
                val reply = if (language == MaxLanguage.ENGLISH) {
                    "Ready to send to ${draft.recipientName}: \"${draft.messageBody}\". Please confirm before I open WhatsApp."
                } else {
                    "${draft.recipientName} ke liye WhatsApp message ready hai: \"${draft.messageBody}\". Confirm karo to bhej doon?"
                }
                CommandExecutionResult(
                    spokenReply = reply,
                    expression = CharacterExpression.THINKING,
                    language = language,
                    executedLocally = true,
                    pendingWhatsAppDraft = draft
                )
            }

            is MaxCommand.CallWhatsApp -> {
                val draft = whatsAppAssistant.prepareDraft(command.recipient, "Voice call", isCall = true)
                val reply = if (language == MaxLanguage.ENGLISH) {
                    "Confirm calling ${draft.recipientName}?"
                } else {
                    "${draft.recipientName} ko call karne ke liye confirm karo."
                }
                CommandExecutionResult(
                    spokenReply = reply,
                    expression = CharacterExpression.LISTENING,
                    language = language,
                    executedLocally = true,
                    pendingWhatsAppDraft = draft
                )
            }

            is MaxCommand.ReadWhatsAppNotifications -> {
                val latest = WhatsAppAssistant.incomingMessages.value.firstOrNull()
                if (latest == null) {
                    CommandExecutionResult(
                        if (language == MaxLanguage.ENGLISH) "No recent WhatsApp notifications found. Make sure Notification Access is enabled." else "Abhi koi recent WhatsApp notification nahi mila. Notification Access enabled hai na?",
                        CharacterExpression.CONFUSED,
                        language,
                        true
                    )
                } else {
                    CommandExecutionResult(
                        "Message from ${latest.sender}: ${latest.body}",
                        CharacterExpression.SPEAKING,
                        language,
                        true
                    )
                }
            }

            is MaxCommand.CompanionVisibility -> {
                onCompanionAction(command.action)
                val reply = when (command.action) {
                    "hide" -> if (language == MaxLanguage.ENGLISH) "Hiding now. Restore me from the dashboard anytime!" else "Chhup raha hoon. Dashboard se wapas bula lena!"
                    "smaller" -> if (language == MaxLanguage.ENGLISH) "Shrinking a bit!" else "Chhota ho gaya!"
                    "larger" -> if (language == MaxLanguage.ENGLISH) "Making myself bigger!" else "Thoda bada ho gaya!"
                    else -> if (language == MaxLanguage.ENGLISH) "I'm right here!" else "Main yahin hoon!"
                }
                CommandExecutionResult(reply, CharacterExpression.HAPPY, language, true)
            }

            is MaxCommand.ToggleSecurityGuard -> {
                onToggleSecurityGuard()
                CommandExecutionResult(
                    if (language == MaxLanguage.ENGLISH) "Toggling Anti-Theft Siren Guard." else "Anti-Theft Siren Guard toggle kar raha hoon.",
                    CharacterExpression.SURPRISED,
                    language,
                    true
                )
            }

            is MaxCommand.ScrollScreen -> {
                val ok = screenVisionEngine.scrollScreen(command.direction)
                if (ok) {
                    CommandExecutionResult(
                        "Scrolling ${command.direction}.",
                        CharacterExpression.HAPPY,
                        language,
                        true
                    )
                } else {
                    CommandExecutionResult(
                        "Enable MAX Screen Vision in Accessibility Settings to scroll pages.",
                        CharacterExpression.CONFUSED,
                        language,
                        true,
                        needsPermission = "ACCESSIBILITY"
                    )
                }
            }

            is MaxCommand.ReadScreenContent, is MaxCommand.ExplainScreen -> {
                val snapshot = screenVisionEngine.captureAccessibilitySnapshot()
                if (snapshot == null || snapshot.visibleText.isBlank()) {
                    CommandExecutionResult(
                        "Enable MAX Screen Vision Accessibility Service or upload a screenshot in the Screen Vision tab.",
                        CharacterExpression.CONFUSED,
                        language,
                        true,
                        needsPermission = "ACCESSIBILITY"
                    )
                } else if (command is MaxCommand.ExplainScreen && settings.allowCloudAi && privacyManager.hasGeminiApiKey()) {
                    when (val ai = geminiAiClient.generateReply(
                        apiKey = privacyManager.getGeminiApiKey(),
                        userPrompt = "Summarize and explain this screen clearly in 2-3 sentences.",
                        history = recentHistory,
                        personality = settings.personality,
                        language = language,
                        screenContext = snapshot.visibleText
                    )) {
                        is GeminiAiClient.AiResult.Success -> {
                            val (expr, text) = PersonalityEngine.parseEmotionAndText(ai.text)
                            CommandExecutionResult(text, expr, language, false, source = ai.model)
                        }
                        is GeminiAiClient.AiResult.Error -> {
                            CommandExecutionResult(
                                "Read from ${snapshot.packageName}: ${snapshot.visibleText.take(260)}",
                                CharacterExpression.SPEAKING,
                                language,
                                true
                            )
                        }
                    }
                } else {
                    CommandExecutionResult(
                        "Screen (${snapshot.packageName}): ${snapshot.visibleText.take(300)}",
                        CharacterExpression.SPEAKING,
                        language,
                        true
                    )
                }
            }

            is MaxCommand.GeneralChat -> {
                if (settings.allowCloudAi && privacyManager.hasGeminiApiKey()) {
                    when (val ai = geminiAiClient.generateReply(
                        apiKey = privacyManager.getGeminiApiKey(),
                        userPrompt = command.prompt,
                        history = recentHistory,
                        personality = settings.personality,
                        language = language
                    )) {
                        is GeminiAiClient.AiResult.Success -> {
                            val (expr, text) = PersonalityEngine.parseEmotionAndText(ai.text)
                            CommandExecutionResult(text, expr, language, false, source = ai.model)
                        }
                        is GeminiAiClient.AiResult.Error -> {
                            CommandExecutionResult(
                                ai.message,
                                CharacterExpression.CONFUSED,
                                language,
                                true,
                                source = "error"
                            )
                        }
                    }
                } else {
                    val (expr, text) = PersonalityEngine.buildOfflineReply(command.prompt, language)
                    CommandExecutionResult(text, expr, language, true, source = "offline-ai")
                }
            }
        }
    }
}
