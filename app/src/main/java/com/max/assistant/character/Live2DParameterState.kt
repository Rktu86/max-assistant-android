package com.max.assistant.character

import com.max.assistant.domain.model.AssistantState
import com.max.assistant.domain.model.CharacterExpression
import kotlin.math.PI
import kotlin.math.sin

/**
 * Module 7: Standard Live2D Cubism parameter state & procedural motion controller.
 *
 * Parameter IDs match the official Live2D Cubism 4/5 standard specification so
 * they bind directly to `Live2DCubismCore` models as well as MAX's OpenGL ES
 * layered procedural renderer.
 */
data class Live2DParameterState(
    val angleX: Float = 0f,       // [-30..30] Head yaw
    val angleY: Float = 0f,       // [-30..30] Head pitch
    val angleZ: Float = 0f,       // [-30..30] Head roll
    val eyeLOpen: Float = 1f,     // [0..1] Left eye openness
    val eyeROpen: Float = 1f,     // [0..1] Right eye openness
    val eyeBallX: Float = 0f,     // [-1..1] Pupil horizontal gaze
    val eyeBallY: Float = 0f,     // [-1..1] Pupil vertical gaze
    val mouthOpenY: Float = 0f,   // [0..1] Lip sync mouth opening
    val mouthForm: Float = 0.25f, // [-1..1] Smile / frown curve
    val browLY: Float = 0f,       // [-1..1] Left brow height
    val browRY: Float = 0f,       // [-1..1] Right brow height
    val cheekBlush: Float = 0.1f, // [0..1] Cheek blush intensity
    val breath: Float = 0f,       // [0..1] Chest breathing cycle
    val hairFront: Float = 0f,    // [-1..1] Hair sway physics
    val hairSide: Float = 0f,     // [-1..1] Side hair sway physics
    val hairBack: Float = 0f      // [-1..1] Back hair sway physics
)

class Live2DMotionController {

    private var elapsedSec = 0f
    private var nextBlinkAtSec = 2.8f
    private var blinkTimerSec = -1f
    private var current = Live2DParameterState()

    fun step(
        dtSec: Float,
        assistantState: AssistantState,
        expression: CharacterExpression,
        audioLevel: Float,
        gazeTargetX: Float = 0f,
        gazeTargetY: Float = 0f
    ): Live2DParameterState {
        val dt = dtSec.coerceIn(0.001f, 0.1f)
        elapsedSec += dt

        // Natural breathing cycle (~3.6s)
        val breathCycle = ((sin(elapsedSec * (2.0 * PI / 3.6)) + 1.0) * 0.5).toFloat()

        // Natural randomized blinking (suppressed when startled/waking up)
        val eyeOpen = computeBlink(dt, assistantState)

        // Hair physics sway lagged behind head motion
        val swayFront = sin(elapsedSec * 1.45).toFloat() * 0.22f
        val swaySide = sin(elapsedSec * 1.2 + 0.7).toFloat() * 0.30f
        val swayBack = sin(elapsedSec * 0.95 + 1.4).toFloat() * 0.35f

        val target = when (assistantState) {
            AssistantState.IDLE -> Live2DParameterState(
                angleX = sin(elapsedSec * 0.55).toFloat() * 4.5f,
                angleY = sin(elapsedSec * 0.42).toFloat() * 2.5f,
                angleZ = sin(elapsedSec * 0.38).toFloat() * 2.0f,
                eyeLOpen = eyeOpen,
                eyeROpen = eyeOpen,
                eyeBallX = (gazeTargetX + sin(elapsedSec * 0.4).toFloat() * 0.18f).coerceIn(-1f, 1f),
                eyeBallY = (gazeTargetY + sin(elapsedSec * 0.33).toFloat() * 0.10f).coerceIn(-1f, 1f),
                mouthOpenY = 0f,
                mouthForm = if (expression == CharacterExpression.HAPPY) 0.8f else 0.25f,
                browLY = 0f,
                browRY = 0f,
                cheekBlush = 0.15f,
                breath = breathCycle,
                hairFront = swayFront,
                hairSide = swaySide,
                hairBack = swayBack
            )

            AssistantState.WAKE_DETECTED -> Live2DParameterState(
                angleX = 0f,
                angleY = 5f,
                angleZ = 2f,
                eyeLOpen = 1f,
                eyeROpen = 1f,
                eyeBallX = 0f,
                eyeBallY = 0.08f,
                mouthOpenY = 0.22f,
                mouthForm = 0.7f,
                browLY = 0.45f,
                browRY = 0.45f,
                cheekBlush = 0.35f,
                breath = breathCycle,
                hairFront = swayFront * 1.4f,
                hairSide = swaySide * 1.4f,
                hairBack = swayBack * 1.2f
            )

            AssistantState.LISTENING -> Live2DParameterState(
                angleX = 3f * sin(elapsedSec * 0.9).toFloat(),
                angleY = 3.5f,
                angleZ = 6f,
                eyeLOpen = eyeOpen.coerceAtLeast(0.92f),
                eyeROpen = eyeOpen.coerceAtLeast(0.92f),
                eyeBallX = gazeTargetX.coerceIn(-0.4f, 0.4f),
                eyeBallY = 0.1f,
                mouthOpenY = (audioLevel * 0.18f).coerceIn(0f, 0.25f),
                mouthForm = 0.45f,
                browLY = 0.25f,
                browRY = 0.25f,
                cheekBlush = 0.28f,
                breath = breathCycle,
                hairFront = swayFront,
                hairSide = swaySide,
                hairBack = swayBack
            )

            AssistantState.PROCESSING -> Live2DParameterState(
                angleX = -7f,
                angleY = 6f,
                angleZ = -5f,
                eyeLOpen = 0.85f,
                eyeROpen = 0.85f,
                eyeBallX = -0.35f,
                eyeBallY = 0.35f,
                mouthOpenY = 0.05f,
                mouthForm = 0f,
                browLY = 0.35f,
                browRY = -0.1f,
                cheekBlush = 0.12f,
                breath = breathCycle,
                hairFront = swayFront * 0.8f,
                hairSide = swaySide * 0.8f,
                hairBack = swayBack * 0.8f
            )

            AssistantState.SPEAKING -> Live2DParameterState(
                angleX = sin(elapsedSec * 2.1).toFloat() * 4f,
                angleY = sin(elapsedSec * 3.0).toFloat() * 2.5f + audioLevel * 3f,
                angleZ = sin(elapsedSec * 1.3).toFloat() * 3.5f,
                eyeLOpen = eyeOpen,
                eyeROpen = eyeOpen,
                eyeBallX = sin(elapsedSec * 0.8).toFloat() * 0.12f,
                eyeBallY = 0f,
                mouthOpenY = (audioLevel * 0.95f).coerceIn(0.05f, 1f),
                mouthForm = if (expression == CharacterExpression.HAPPY) 0.85f else 0.4f,
                browLY = if (expression == CharacterExpression.HAPPY) 0.3f else 0.1f,
                browRY = if (expression == CharacterExpression.HAPPY) 0.3f else 0.1f,
                cheekBlush = 0.3f,
                breath = breathCycle,
                hairFront = swayFront * 1.25f,
                hairSide = swaySide * 1.2f,
                hairBack = swayBack * 1.15f
            )

            AssistantState.HAPPY -> Live2DParameterState(
                angleX = sin(elapsedSec * 1.4).toFloat() * 5f,
                angleY = 4f,
                angleZ = 7f,
                eyeLOpen = 0.72f,
                eyeROpen = 0.72f,
                eyeBallX = 0f,
                eyeBallY = 0f,
                mouthOpenY = 0.25f,
                mouthForm = 1f,
                browLY = 0.35f,
                browRY = 0.35f,
                cheekBlush = 0.65f,
                breath = breathCycle,
                hairFront = swayFront * 1.3f,
                hairSide = swaySide * 1.3f,
                hairBack = swayBack * 1.2f
            )

            AssistantState.CONFUSED, AssistantState.ERROR -> Live2DParameterState(
                angleX = -5f,
                angleY = -2f,
                angleZ = -10f,
                eyeLOpen = 0.95f,
                eyeROpen = 0.7f,
                eyeBallX = 0.25f,
                eyeBallY = -0.15f,
                mouthOpenY = 0.12f,
                mouthForm = -0.55f,
                browLY = 0.4f,
                browRY = -0.35f,
                cheekBlush = 0.05f,
                breath = breathCycle,
                hairFront = swayFront * 0.7f,
                hairSide = swaySide * 0.7f,
                hairBack = swayBack * 0.7f
            )
        }

        // Smooth interpolation for natural Live2D motion blending
        val alpha = (dt * 9.5f).coerceIn(0f, 1f)
        val mouthAlpha = (dt * 22f).coerceIn(0f, 1f)
        current = Live2DParameterState(
            angleX = lerp(current.angleX, target.angleX, alpha),
            angleY = lerp(current.angleY, target.angleY, alpha),
            angleZ = lerp(current.angleZ, target.angleZ, alpha),
            eyeLOpen = lerp(current.eyeLOpen, target.eyeLOpen, (dt * 28f).coerceIn(0f, 1f)),
            eyeROpen = lerp(current.eyeROpen, target.eyeROpen, (dt * 28f).coerceIn(0f, 1f)),
            eyeBallX = lerp(current.eyeBallX, target.eyeBallX, alpha),
            eyeBallY = lerp(current.eyeBallY, target.eyeBallY, alpha),
            mouthOpenY = lerp(current.mouthOpenY, target.mouthOpenY, mouthAlpha),
            mouthForm = lerp(current.mouthForm, target.mouthForm, alpha),
            browLY = lerp(current.browLY, target.browLY, alpha),
            browRY = lerp(current.browRY, target.browRY, alpha),
            cheekBlush = lerp(current.cheekBlush, target.cheekBlush, alpha),
            breath = target.breath,
            hairFront = target.hairFront,
            hairSide = target.hairSide,
            hairBack = target.hairBack
        )
        return current
    }

    private fun computeBlink(dt: Float, state: AssistantState): Float {
        if (state == AssistantState.WAKE_DETECTED) return 1f
        if (blinkTimerSec >= 0f) {
            blinkTimerSec += dt
            val duration = 0.16f
            return when {
                blinkTimerSec < duration * 0.45f -> 1f - (blinkTimerSec / (duration * 0.45f))
                blinkTimerSec < duration -> ((blinkTimerSec - duration * 0.45f) / (duration * 0.55f))
                else -> {
                    blinkTimerSec = -1f
                    nextBlinkAtSec = elapsedSec + 2.4f + ((elapsedSec * 7f) % 2.2f)
                    1f
                }
            }.coerceIn(0f, 1f)
        }
        if (elapsedSec >= nextBlinkAtSec) {
            blinkTimerSec = 0f
        }
        return 1f
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
