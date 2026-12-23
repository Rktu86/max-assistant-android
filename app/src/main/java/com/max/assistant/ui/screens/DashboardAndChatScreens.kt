package com.max.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.max.assistant.domain.model.AssistantState
import com.max.assistant.domain.model.ChatMessage
import com.max.assistant.ui.MaxViewModel
import com.max.assistant.ui.components.AnimatedCharacterStage
import com.max.assistant.ui.components.AudioWaveform
import com.max.assistant.ui.theme.MaxColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    viewModel: MaxViewModel,
    onNavigate: (String) -> Unit,
    onRequestMicAndListen: () -> Unit
) {
    val activeChar by viewModel.activeCharacter.collectAsStateWithLifecycle()
    val state by viewModel.assistantState.collectAsStateWithLifecycle()
    val expression by viewModel.expression.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val device by viewModel.deviceStatus.collectAsStateWithLifecycle()
    val guardArmed by viewModel.isGuardArmed.collectAsStateWithLifecycle()
    val companionOn by viewModel.isCompanionShowing.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val draft by viewModel.pendingWhatsAppDraft.collectAsStateWithLifecycle()

    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refreshDeviceStatus()
        while (true) {
            val now = Date()
            clockText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
            dateText = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(now)
            delay(30_000L)
        }
    }

    draft?.let { d ->
        WhatsAppConfirmDialog(
            recipient = d.recipientName,
            message = d.messageBody,
            isCall = d.isCall,
            onConfirm = { viewModel.confirmAndSendDraft() },
            onDismiss = { viewModel.dismissDraft() }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "MAX AI",
                        color = MaxColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = dateText,
                        color = MaxColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = clockText,
                        color = MaxColors.BlueAccent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = { onNavigate("privacy") }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = MaxColors.TextPrimary)
                    }
                }
            }
        }

        // Animated Live2D/Anime companion stage
        item {
            AnimatedCharacterStage(
                character = activeChar,
                assistantState = state,
                expression = expression,
                audioLevel = audioLevel,
                height = 290.dp
            )
        }

        // Voice Activation Orb & Waveform
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaxColors.SurfaceCard)
                    .border(1.dp, MaxColors.BorderGlow, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AudioWaveform(
                    audioLevel = audioLevel,
                    active = state == AssistantState.LISTENING || state == AssistantState.SPEAKING
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (state == AssistantState.LISTENING || state == AssistantState.SPEAKING) {
                                viewModel.stopVoiceInteraction()
                            } else {
                                onRequestMicAndListen()
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (state == AssistantState.LISTENING) MaxColors.BlueAccent else MaxColors.PurplePrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = if (state == AssistantState.LISTENING) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (state == AssistantState.LISTENING) "Stop Listening" else "Bolo Max",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = { viewModel.toggleFloatingCompanion() },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (companionOn) "Hide Float" else "Float MAX")
                    }
                }

                // Latest transcript preview
                messages.lastOrNull()?.let { latest ->
                    Text(
                        text = if (latest.isUser) "You: ${latest.text}" else "MAX: ${latest.text}",
                        color = MaxColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 2
                    )
                }
            }
        }

        // Status cards: Battery & Security Guard
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatusTile(
                    title = "Battery",
                    value = "${device.batteryPercent}%${if (device.isCharging) " ⚡" else ""}",
                    icon = Icons.Rounded.BatteryChargingFull,
                    accent = MaxColors.EmeraldOk,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("controls") }
                )
                StatusTile(
                    title = "Siren Guard",
                    value = if (guardArmed) "ARMED" else "Standby",
                    icon = Icons.Rounded.Security,
                    accent = if (guardArmed) MaxColors.RoseAlert else MaxColors.BlueAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate("security") }
                )
            }
        }

        // Quick Module Shortcuts
        item {
            Text(
                text = "Quick Shortcuts",
                color = MaxColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickShortcutCard("Torch", Icons.Rounded.FlashlightOn, Modifier.weight(1f)) {
                    viewModel.toggleTorch(!device.isTorchOn)
                }
                QuickShortcutCard("WhatsApp", Icons.Rounded.Chat, Modifier.weight(1f)) {
                    onNavigate("whatsapp")
                }
                QuickShortcutCard("Vision", Icons.Rounded.Visibility, Modifier.weight(1f)) {
                    onNavigate("vision")
                }
                QuickShortcutCard("Upload", Icons.Rounded.UploadFile, Modifier.weight(1f)) {
                    onNavigate("upload")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onNavigate("customize") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Customize")
                }
                OutlinedButton(
                    onClick = { onNavigate("library") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Live2D Library")
                }
            }
        }
    }
}

@Composable
fun ConversationScreen(
    viewModel: MaxViewModel,
    onRequestMicAndListen: () -> Unit
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val state by viewModel.assistantState.collectAsStateWithLifecycle()
    val expression by viewModel.expression.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val activeChar by viewModel.activeCharacter.collectAsStateWithLifecycle()
    val draft by viewModel.pendingWhatsAppDraft.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }

    val suggestions = listOf(
        "Bolo Max, tum kya kar sakte ho?",
        "Battery kitni hai?",
        "Torch on karo",
        "Subah 6 baje alarm lagao",
        "YouTube open karo",
        "Rahul ko WhatsApp message bhejo ki main ghar aa raha hoon"
    )

    draft?.let { d ->
        WhatsAppConfirmDialog(
            recipient = d.recipientName,
            message = d.messageBody,
            isCall = d.isCall,
            onConfirm = { viewModel.confirmAndSendDraft() },
            onDismiss = { viewModel.dismissDraft() }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedCharacterStage(
            character = activeChar,
            assistantState = state,
            expression = expression,
            audioLevel = audioLevel,
            height = 170.dp
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(suggestions) { prompt ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaxColors.SurfaceCard)
                        .border(1.dp, MaxColors.BorderGlow, RoundedCornerShape(50))
                        .clickable { viewModel.submitUserPrompt(prompt) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(prompt, color = MaxColors.PurpleSoft, fontSize = 11.sp, maxLines = 1)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatBubble(msg)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask MAX in Hindi, English or Hinglish…", fontSize = 13.sp) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaxColors.PurplePrimary,
                    unfocusedBorderColor = MaxColors.BorderGlow,
                    focusedTextColor = MaxColors.TextPrimary,
                    unfocusedTextColor = MaxColors.TextPrimary,
                    focusedContainerColor = MaxColors.SurfaceCard,
                    unfocusedContainerColor = MaxColors.SurfaceCard
                )
            )
            IconButton(
                onClick = onRequestMicAndListen,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaxColors.BlueAccent)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Voice", tint = MaxColors.DeepSpace)
            }
            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        viewModel.submitUserPrompt(inputText)
                        inputText = ""
                    }
                },
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaxColors.PurplePrimary)
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Send", tint = Color.White)
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (message.isUser) 18.dp else 4.dp,
                        bottomEnd = if (message.isUser) 4.dp else 18.dp
                    )
                )
                .background(
                    if (message.isUser) {
                        Brush.horizontalGradient(listOf(MaxColors.PurplePrimary, Color(0xFF6D28D9)))
                    } else {
                        Brush.horizontalGradient(listOf(MaxColors.SurfaceCard, MaxColors.SurfaceElevated))
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                color = MaxColors.TextPrimary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            if (!message.isUser) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${message.source} • ${message.expression.displayName}",
                    color = MaxColors.TextSecondary,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun StatusTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaxColors.SurfaceCard)
            .border(1.dp, MaxColors.BorderGlow, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
        Column {
            Text(title, color = MaxColors.TextSecondary, fontSize = 11.sp)
            Text(value, color = MaxColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun QuickShortcutCard(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaxColors.SurfaceCard)
            .border(1.dp, MaxColors.BorderGlow, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = MaxColors.BlueAccent, modifier = Modifier.size(22.dp))
        Text(label, color = MaxColors.TextPrimary, fontSize = 11.sp)
    }
}

@Composable
fun WhatsAppConfirmDialog(
    recipient: String,
    message: String,
    isCall: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaxColors.SurfaceCard,
        title = {
            Text(
                text = if (isCall) "Confirm WhatsApp Call" else "Confirm WhatsApp Message",
                color = MaxColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Recipient: $recipient", color = MaxColors.BlueAccent, fontWeight = FontWeight.SemiBold)
                if (!isCall) {
                    Text("Message: \"$message\"", color = MaxColors.TextPrimary)
                }
                Text(
                    "MAX will open WhatsApp via official Android intent so you stay in full control.",
                    color = MaxColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaxColors.EmeraldOk)
            ) {
                Text(if (isCall) "Call" else "Open & Send", color = MaxColors.DeepSpace)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MaxColors.TextSecondary)
            }
        }
    )
}
