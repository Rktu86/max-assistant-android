package com.max.assistant.command

import com.max.assistant.domain.model.MaxCommand
import com.max.assistant.domain.model.MaxLanguage
import java.util.Locale

/**
 * Module 12: Language detector and natural-language intent parser for
 * English, Hindi (Devanagari), and Hinglish commands.
 *
 * Pure Kotlin so it runs fast on-device offline and is covered by JUnit tests.
 */
object IntentParser {

    private val hindiMarkers = setOf(
        "karo", "kholo", "bhejo", "kitni", "hai", "lagao", "baje", "subah", "shaam",
        "raat", "mujhe", "tum", "kya", "main", "ghar", "aa", "raha", "band", "chalu",
        "batao", "meri", "mera", "dikhao", "chhupa", "chota", "bada", "padho"
    )

    fun detectLanguage(input: String, fallback: MaxLanguage = MaxLanguage.HINGLISH): MaxLanguage {
        if (input.any { it in '\u0900'..'\u097F' }) {
            return MaxLanguage.HINDI
        }
        val tokens = input.lowercase(Locale.ROOT).split(Regex("\\s+")).toSet()
        return if (tokens.intersect(hindiMarkers).isNotEmpty()) {
            MaxLanguage.HINGLISH
        } else {
            fallback
        }
    }

    fun parse(rawInput: String): MaxCommand {
        val cleaned = rawInput
            .trim()
            .replace(Regex("^(bolo max|hey max|hi max|hello max|max)[,:\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
        val lower = cleaned.lowercase(Locale.ROOT)

        if (lower.isBlank()) return MaxCommand.GeneralChat(rawInput)

        // Cancel / stop conversation
        if (lower in setOf("stop", "cancel", "chup", "ruko", "bas", "band karo")) {
            return MaxCommand.CancelConversation
        }

        // Companion overlay controls
        if ("hide yourself" in lower || "chhup jao" in lower || "chhupa do" in lower || "hide max" in lower) {
            return MaxCommand.CompanionVisibility("hide")
        }
        if ("show yourself" in lower || "saamne aao" in lower || "dikho" in lower || "show max" in lower) {
            return MaxCommand.CompanionVisibility("show")
        }
        if ("home screen" in lower) {
            return MaxCommand.CompanionVisibility("home")
        }
        if ("smaller" in lower || "chhota" in lower || "chota" in lower) {
            return MaxCommand.CompanionVisibility("smaller")
        }
        if ("larger" in lower || "bigger" in lower || "bada" in lower) {
            return MaxCommand.CompanionVisibility("larger")
        }

        // Flashlight / Torch
        if ("torch" in lower || "flashlight" in lower || "flash light" in lower || "light" in lower) {
            val turnOff = listOf("off", "band", "close", "disable").any { it in lower }
            val turnOn = listOf("on", "chalu", "open", "start", "enable", "jala").any { it in lower }
            if (turnOff) return MaxCommand.ToggleTorch(false)
            if (turnOn) return MaxCommand.ToggleTorch(true)
        }

        // Wi-Fi & Bluetooth settings
        if ("wifi" in lower || "wi-fi" in lower) return MaxCommand.OpenWifiSettings
        if ("bluetooth" in lower) return MaxCommand.OpenBluetoothSettings

        // Battery
        if ("battery" in lower || "charging" in lower || "charge kitna" in lower) {
            return MaxCommand.QueryBattery
        }

        // Volume control
        if ("volume" in lower || "awaz" in lower || "sound" in lower) {
            val percent = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            return when {
                percent != null -> MaxCommand.SetVolume(percent.coerceIn(0, 100))
                "mute" in lower || "silent" in lower || "zero" in lower -> MaxCommand.SetVolume(0)
                "max" in lower || "full" in lower -> MaxCommand.SetVolume(100)
                "up" in lower || "badhao" in lower || "zyada" in lower -> MaxCommand.SetVolume(80)
                "down" in lower || "kam" in lower -> MaxCommand.SetVolume(30)
                else -> MaxCommand.SetVolume(60)
            }
        }

        // Brightness control
        if ("brightness" in lower || "roshni" in lower) {
            val percent = Regex("(\\d{1,3})").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            return when {
                percent != null -> MaxCommand.SetBrightness(percent.coerceIn(5, 100))
                "full" in lower || "max" in lower || "badhao" in lower -> MaxCommand.SetBrightness(90)
                "low" in lower || "kam" in lower -> MaxCommand.SetBrightness(25)
                else -> MaxCommand.SetBrightness(60)
            }
        }

        // Alarms (supports "Subah 6 baje alarm lagao", "set alarm for 7:30 am", etc.)
        if ("alarm" in lower) {
            val timeMatch = parseAlarmTime(lower)
            if (timeMatch != null) {
                return MaxCommand.SetAlarm(
                    hour24 = timeMatch.first,
                    minute = timeMatch.second,
                    label = "MAX Alarm"
                )
            }
        }

        // WhatsApp call
        val waCallRegex = Regex("(?:call|phone)\\s+(.+?)\\s+(?:on|par)\\s+whatsapp", RegexOption.IGNORE_CASE)
        waCallRegex.find(cleaned)?.let {
            return MaxCommand.CallWhatsApp(it.groupValues[1].trim())
        }

        // WhatsApp read incoming notifications
        if ("whatsapp" in lower && listOf("read", "padho", "latest", "incoming", "notification").any { it in lower }) {
            return MaxCommand.ReadWhatsAppNotifications
        }

        // WhatsApp send message (Hinglish: "Rahul ko WhatsApp message bhejo ki main ghar aa raha hoon")
        val waHinglish = Regex(
            "^(.+?)\\s+ko\\s+whatsapp\\s+(?:message|msg)?\\s*bhejo(?:\\s+ki\\s+|\\s+)(.+)$",
            RegexOption.IGNORE_CASE
        )
        waHinglish.find(cleaned)?.let {
            return MaxCommand.SendWhatsApp(
                recipient = it.groupValues[1].trim(),
                message = it.groupValues[2].trim()
            )
        }

        // WhatsApp send message (English: "send whatsapp message to Rahul saying I am coming home")
        val waEnglish = Regex(
            "(?:send\\s+)?whatsapp\\s+(?:message\\s+|msg\\s+)?to\\s+(.+?)\\s+(?:saying|that|:)\\s+(.+)$",
            RegexOption.IGNORE_CASE
        )
        waEnglish.find(cleaned)?.let {
            return MaxCommand.SendWhatsApp(
                recipient = it.groupValues[1].trim(),
                message = it.groupValues[2].trim()
            )
        }

        // Anti-theft guard toggle
        if ("security guard" in lower || "anti theft" in lower || "anti-theft" in lower || "siren guard" in lower) {
            return MaxCommand.ToggleSecurityGuard
        }

        // Screen vision & scrolling
        if ("scroll down" in lower || "neeche scroll" in lower) return MaxCommand.ScrollScreen("down")
        if ("scroll up" in lower || "upar scroll" in lower) return MaxCommand.ScrollScreen("up")
        if ("read screen" in lower || "screen padho" in lower) return MaxCommand.ReadScreenContent
        if ("explain screen" in lower || "summarize screen" in lower || "screen samjhao" in lower) {
            return MaxCommand.ExplainScreen
        }

        // Settings
        if (lower == "settings" || lower == "open settings" || lower == "settings kholo") {
            return MaxCommand.OpenSystemSettings("general")
        }

        // Open app (English: "open YouTube", Hinglish: "YouTube open karo" / "YouTube kholo")
        val openEn = Regex("^(?:open|launch|start)\\s+(.+)$", RegexOption.IGNORE_CASE)
        openEn.find(cleaned)?.let {
            return MaxCommand.OpenApp(it.groupValues[1].trim())
        }
        val openHi = Regex("^(.+?)\\s+(?:open karo|kholo|chalu karo)$", RegexOption.IGNORE_CASE)
        openHi.find(cleaned)?.let {
            return MaxCommand.OpenApp(it.groupValues[1].trim())
        }

        return MaxCommand.GeneralChat(cleaned)
    }

    private fun parseAlarmTime(lower: String): Pair<Int, Int>? {
        val colonMatch = Regex("(\\d{1,2}):(\\d{2})\\s*(am|pm)?").find(lower)
        val simpleMatch = Regex("(\\d{1,2})\\s*(baje|am|pm)").find(lower)

        var hour: Int
        var minute: Int
        var meridiem: String?

        when {
            colonMatch != null -> {
                hour = colonMatch.groupValues[1].toIntOrNull() ?: return null
                minute = colonMatch.groupValues[2].toIntOrNull() ?: 0
                meridiem = colonMatch.groupValues[3].ifBlank { null }
            }
            simpleMatch != null -> {
                hour = simpleMatch.groupValues[1].toIntOrNull() ?: return null
                minute = 0
                val token = simpleMatch.groupValues[2]
                meridiem = if (token == "am" || token == "pm") token else null
            }
            else -> return null
        }

        if (meridiem == null) {
            if ("shaam" in lower || "raat" in lower || "evening" in lower || "night" in lower) {
                if (hour in 1..11) hour += 12
            } else if ("subah" in lower || "morning" in lower) {
                if (hour == 12) hour = 0
            }
        } else {
            if (meridiem == "pm" && hour in 1..11) hour += 12
            if (meridiem == "am" && hour == 12) hour = 0
        }

        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }
}
