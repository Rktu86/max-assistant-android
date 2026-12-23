package com.max.assistant.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.max.assistant.R
import com.max.assistant.character.Live2DMotionController
import com.max.assistant.character.Live2DParameterState
import com.max.assistant.domain.model.AssistantState
import com.max.assistant.domain.model.CharacterExpression
import com.max.assistant.domain.model.CharacterProfile
import com.max.assistant.ui.theme.MaxColors
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * Animated Anime Companion stage driven in real-time by Live2DMotionController.
 *
 * Applies continuous 60fps breathing, head sway, eye-gaze tracking (touch drag),
 * floating parallax, state-reactive glow rings, blink overlay, lip-sync pulse,
 * and floating ambient particles around either the default MAX artwork or any
 * user-uploaded character image.
 */
@Composable
fun AnimatedCharacterStage(
    character: CharacterProfile?,
    assistantState: AssistantState,
    expression: CharacterExpression,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    height: Dp = 300.dp,
    showStateBadge: Boolean = true
) {
    val controller = remember { Live2DMotionController() }
    var params by remember { mutableStateOf(Live2DParameterState()) }
    var gazeX by remember { mutableFloatStateOf(0f) }
    var gazeY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(assistantState, expression, audioLevel) {
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dt = (frameNs - lastFrameNs) / 1_000_000_000f
                    params = controller.step(
                        dtSec = dt,
                        assistantState = assistantState,
                        expression = expression,
                        audioLevel = audioLevel,
                        gazeTargetX = gazeX,
                        gazeTargetY = gazeY
                    )
                }
                lastFrameNs = frameNs
            }
        }
    }

    val auraColor = when (assistantState) {
        AssistantState.LISTENING -> MaxColors.BlueAccent
        AssistantState.WAKE_DETECTED -> MaxColors.CyanGlow
        AssistantState.PROCESSING -> MaxColors.AmberWarn
        AssistantState.SPEAKING -> MaxColors.PurplePrimary
        AssistantState.HAPPY -> MaxColors.EmeraldOk
        AssistantState.ERROR, AssistantState.CONFUSED -> MaxColors.RoseAlert
        AssistantState.IDLE -> MaxColors.PurplePrimary
    }

    val scaleBase = character?.scale ?: 1.0f
    val breathScale = 1f + params.breath * 0.022f + params.mouthOpenY * 0.015f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0E1128),
                        Color(0xFF0A0B1B),
                        Color(0xFF14102E)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(auraColor.copy(alpha = 0.55f), MaxColors.BorderGlow)
                ),
                shape = RoundedCornerShape(28.dp)
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        gazeX = 0f
                        gazeY = 0f
                    }
                ) { change, dragAmount ->
                    change.consume()
                    gazeX = (gazeX + dragAmount.x / 180f).coerceIn(-1f, 1f)
                    gazeY = (gazeY - dragAmount.y / 180f).coerceIn(-1f, 1f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Ambient aura glow + particle sparkles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.52f)
            val pulseRadius = size.minDimension * (0.38f + params.breath * 0.04f + audioLevel * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(auraColor.copy(alpha = 0.30f), Color.Transparent),
                    center = center,
                    radius = pulseRadius * 1.45f
                ),
                radius = pulseRadius * 1.45f,
                center = center
            )

            // Reactive ambient orbs
            for (i in 0..8) {
                val angle = (i * 40f + params.hairSide * 25f) * (Math.PI / 180.0)
                val dist = size.minDimension * (0.30f + (i % 3) * 0.09f)
                val x = center.x + (kotlin.math.cos(angle) * dist).toFloat()
                val y = center.y + (kotlin.math.sin(angle) * dist * 0.8f).toFloat() - params.breath * 10f
                drawCircle(
                    color = if (i % 2 == 0) auraColor.copy(alpha = 0.45f) else MaxColors.CyanGlow.copy(alpha = 0.35f),
                    radius = (2.5f + (i % 3) * 1.4f),
                    center = Offset(x, y)
                )
            }
        }

        // Character artwork with live breathing, head tilt, gaze shift & floating motion
        Box(
            modifier = Modifier
                .size(height * 0.88f)
                .graphicsLayer {
                    scaleX = scaleBase * breathScale
                    scaleY = scaleBase * breathScale
                    rotationZ = params.angleZ * 0.55f + params.hairFront * 2f
                    translationX = (character?.offsetX ?: 0f) + params.eyeBallX * 14f
                    translationY = (character?.offsetY ?: 0f) - params.breath * 8f - params.angleY * 0.6f
                    cameraDistance = 12f * density
                    rotationY = params.angleX * 0.45f
                }
                .clip(RoundedCornerShape(26.dp))
                .border(
                    width = 2.dp,
                    brush = Brush.verticalGradient(
                        listOf(auraColor.copy(alpha = 0.8f), MaxColors.BlueAccent.copy(alpha = 0.35f))
                    ),
                    shape = RoundedCornerShape(26.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            val filePath = character?.assetPath.orEmpty()
            if (filePath.isNotBlank() && File(filePath).exists()) {
                AsyncImage(
                    model = File(filePath),
                    contentDescription = character?.name ?: "MAX Companion",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.max_default_character),
                    contentDescription = "MAX Anime Companion",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Subtle dynamic blink shimmer overlay synced to Live2D ParamEyeLOpen
            if (params.eyeLOpen < 0.35f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x280B0E20))
                )
            }

            // Lip-sync voice ring overlay at bottom edge when speaking
            if (assistantState == AssistantState.SPEAKING && params.mouthOpenY > 0.08f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .width((36f + params.mouthOpenY * 68f).dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(MaxColors.BlueAccent, MaxColors.PurplePrimary, MaxColors.CyanGlow)
                            )
                        )
                )
            }
        }

        if (showStateBadge) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xAA0C0F22))
                    .border(1.dp, auraColor.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(auraColor)
                )
                Text(
                    text = "${assistantState.name.replace("_", " ")} • ${expression.displayName}",
                    color = MaxColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Character name pill
        Text(
            text = character?.name ?: "MAX",
            color = MaxColors.TextSecondary,
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xAA0C0F22))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Glowing audio waveform visualizer reacting to microphone/TTS audio level.
 */
@Composable
fun AudioWaveform(
    audioLevel: Float,
    active: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 18
) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Row(
        modifier = modifier.height(38.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(barCount) { idx ->
            val wave = abs(sin(phase + idx * 0.48f))
            val amplitude = if (active) {
                (0.22f + wave * 0.55f + audioLevel * 0.55f).coerceIn(0.18f, 1f)
            } else {
                0.15f + wave * 0.08f
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((34 * amplitude).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            if (active) {
                                listOf(MaxColors.CyanGlow, MaxColors.PurplePrimary)
                            } else {
                                listOf(MaxColors.BorderGlow, MaxColors.SurfaceElevated)
                            }
                        )
                    )
            )
        }
    }
}
