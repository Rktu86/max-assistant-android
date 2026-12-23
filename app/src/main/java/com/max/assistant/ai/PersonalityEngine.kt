package com.max.assistant.ai

import com.max.assistant.domain.model.CharacterExpression
import com.max.assistant.domain.model.MaxLanguage
import com.max.assistant.domain.model.PersonalityPreset

/**
 * Module 10: Character Personality Engine.
 *
 * Crafts system prompts, emotion-tagged replies, and natural Hindi/English/Hinglish
 * offline fallback responses.
 */
object PersonalityEngine {

    private val emotionTagRegex = Regex("^\\[(HAPPY|LISTENING|THINKING|SURPRISED|CONFUSED|NEUTRAL)]\\s*")

    fun buildSystemPrompt(
        personality: PersonalityPreset,
        language: MaxLanguage
    ): String {
        val languageInstruction = when (language) {
            MaxLanguage.HINDI -> "Reply primarily in natural conversational Hindi."
            MaxLanguage.ENGLISH -> "Reply in natural conversational English."
            MaxLanguage.HINGLISH -> "Reply in natural Hinglish (friendly mix of Hindi and English written in Latin script, e.g. 'Main tumhari help kar sakta hoon')."
        }
        return """
            You are MAX, an intelligent, living anime AI personal assistant on Android.
            Personality: ${personality.systemPromptAddon}
            $languageInstruction
            Keep responses concise (1–3 sentences) so they sound natural when spoken aloud.
            Start your reply with one emotion tag from: [HAPPY], [THINKING], [SURPRISED], [CONFUSED], or [NEUTRAL].
        """.trimIndent()
    }

    fun parseEmotionAndText(raw: String): Pair<CharacterExpression, String> {
        val trimmed = raw.trim()
        val match = emotionTagRegex.find(trimmed)
        if (match != null) {
            val tag = match.groupValues[1]
            val expr = when (tag) {
                "HAPPY" -> CharacterExpression.HAPPY
                "LISTENING" -> CharacterExpression.LISTENING
                "THINKING" -> CharacterExpression.THINKING
                "SURPRISED" -> CharacterExpression.SURPRISED
                "CONFUSED" -> CharacterExpression.CONFUSED
                else -> CharacterExpression.NEUTRAL
            }
            val clean = trimmed.removeRange(match.range).trim()
            return expr to clean
        }
        return inferExpressionFromText(trimmed) to trimmed
    }

    fun inferExpressionFromText(text: String): CharacterExpression {
        val lower = text.lowercase()
        return when {
            listOf("sorry", "error", "failed", "nahi mila", "samajh nahi", "unable").any { it in lower } ->
                CharacterExpression.CONFUSED
            listOf("wow", "awesome", "great", "namaste", "done", "ho gaya", "ready", "happy", "shukriya").any { it in lower } ->
                CharacterExpression.HAPPY
            listOf("checking", "thinking", "soch", "analyzing").any { it in lower } ->
                CharacterExpression.THINKING
            listOf("alert", "warning", "alarm", "oh!").any { it in lower } ->
                CharacterExpression.SURPRISED
            else -> CharacterExpression.NEUTRAL
        }
    }

    fun buildOfflineReply(prompt: String, language: MaxLanguage): Pair<CharacterExpression, String> {
        val lower = prompt.lowercase()
        return when {
            "kya kar sakte" in lower || "what can you do" in lower -> {
                CharacterExpression.HAPPY to if (language == MaxLanguage.ENGLISH) {
                    "I'm MAX, your personal AI assistant. I can open apps, prepare WhatsApp messages, toggle flashlight, set alarms, check battery, read your screen, and guard your phone!"
                } else {
                    "Main tumhara personal AI assistant MAX hoon. Main apps open kar sakta hoon, WhatsApp messages prepare kar sakta hoon, torch, alarm, battery control aur screen read karne mein madad kar sakta hoon."
                }
            }
            "who are you" in lower || "kaun ho" in lower || "tumhara naam" in lower -> {
                CharacterExpression.HAPPY to if (language == MaxLanguage.ENGLISH) {
                    "I'm MAX — your living anime AI companion on Android!"
                } else {
                    "Main MAX hoon — tumhara personal anime AI companion!"
                }
            }
            "thank" in lower || "shukriya" in lower || "dhanyawad" in lower -> {
                CharacterExpression.HAPPY to if (language == MaxLanguage.ENGLISH) {
                    "Anytime! Just say 'Bolo Max' whenever you need me."
                } else {
                    "Koi baat nahi! Jab bhi zaroorat ho, bas 'Bolo Max' bol dena."
                }
            }
            else -> {
                CharacterExpression.THINKING to if (language == MaxLanguage.ENGLISH) {
                    "I'm currently in offline mode. Add your Gemini API key in Privacy Settings for full AI conversations, or ask me to open apps, toggle torch, set alarms, check battery, or message on WhatsApp."
                } else {
                    "Abhi main offline mode mein hoon. Full AI chat ke liye Privacy Settings mein Gemini API key add karo. Tab tak torch, alarm, battery, app launch ya WhatsApp message bol sakte ho!"
                }
            }
        }
    }
}
