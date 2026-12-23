package com.max.assistant

import com.max.assistant.ai.PersonalityEngine
import com.max.assistant.character.Live2DMotionController
import com.max.assistant.command.IntentParser
import com.max.assistant.domain.model.AssistantState
import com.max.assistant.domain.model.CharacterExpression
import com.max.assistant.domain.model.MaxCommand
import com.max.assistant.domain.model.MaxLanguage
import com.max.assistant.voice.WakeWordDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaxCoreUnitTest {

    @Test
    fun wakeWord_detectsBoloMaxAndExtractsCommand() {
        val result = WakeWordDetector.detect("Bolo Max, torch on karo!")
        assertTrue(result.detected)
        assertEquals("bolo max", result.matchedPhrase)
        assertEquals("torch on karo", result.trailingCommand)
    }

    @Test
    fun intentParser_parsesHinglishTorchAlarmAndWhatsApp() {
        assertEquals(MaxCommand.ToggleTorch(true), IntentParser.parse("Max torch on karo"))
        assertEquals(MaxCommand.ToggleTorch(false), IntentParser.parse("torch band karo"))
        assertEquals(MaxCommand.QueryBattery, IntentParser.parse("Battery kitni hai?"))
        assertEquals(MaxCommand.OpenBluetoothSettings, IntentParser.parse("Bluetooth kholo"))
        assertEquals(MaxCommand.OpenApp("YouTube"), IntentParser.parse("YouTube open karo"))
        assertEquals(
            MaxCommand.SetAlarm(6, 0, "MAX Alarm"),
            IntentParser.parse("Subah 6 baje alarm lagao")
        )
        assertEquals(
            MaxCommand.SendWhatsApp("Rahul", "main ghar aa raha hoon"),
            IntentParser.parse("Max, Rahul ko WhatsApp message bhejo ki main ghar aa raha hoon")
        )
    }

    @Test
    fun intentParser_detectsLanguagesCorrectly() {
        assertEquals(MaxLanguage.HINGLISH, IntentParser.detectLanguage("Torch on karo"))
        assertEquals(MaxLanguage.HINDI, IntentParser.detectLanguage("बोलो मैक्स बैटरी कितनी है"))
        assertEquals(
            MaxLanguage.ENGLISH,
            IntentParser.detectLanguage("Open YouTube please", fallback = MaxLanguage.ENGLISH)
        )
    }

    @Test
    fun personalityEngine_parsesEmotionTags() {
        val (expr, text) = PersonalityEngine.parseEmotionAndText("[HAPPY] Namaste! Main ready hoon.")
        assertEquals(CharacterExpression.HAPPY, expr)
        assertEquals("Namaste! Main ready hoon.", text)
    }

    @Test
    fun live2DMotionController_drivesLipSyncDuringSpeaking() {
        val controller = Live2DMotionController()
        var state = controller.step(0.016f, AssistantState.IDLE, CharacterExpression.NEUTRAL, 0f)
        repeat(10) {
            state = controller.step(0.032f, AssistantState.SPEAKING, CharacterExpression.HAPPY, 0.9f)
        }
        assertTrue("Expected mouthOpenY to increase while speaking", state.mouthOpenY > 0.3f)
        assertTrue("Expected happy mouth form", state.mouthForm > 0.5f)
    }
}
