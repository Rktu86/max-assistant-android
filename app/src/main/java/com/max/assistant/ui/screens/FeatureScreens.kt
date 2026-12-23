package com.max.assistant.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.max.assistant.ui.MaxViewModel
import com.max.assistant.ui.theme.MaxColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WhatsAppAssistantScreen(viewModel: MaxViewModel) {
    var recipient by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val incoming by viewModel.incomingWhatsApp.collectAsStateWithLifecycle()
    val draft by viewModel.pendingWhatsAppDraft.collectAsStateWithLifecycle()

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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("WhatsApp Assistant", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Confirm recipients & messages before sending via official intents.", color = MaxColors.TextSecondary, fontSize = 12.sp)
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = recipient,
                    onValueChange = { recipient = it },
                    label = { Text("Recipient Name (e.g. Rahul)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message (Hindi / English / Hinglish)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (recipient.isNotBlank() && message.isNotBlank()) {
                                viewModel.prepareWhatsAppDraft(recipient, message, isCall = false)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaxColors.EmeraldOk)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Prepare Send", color = MaxColors.DeepSpace)
                    }
                    OutlinedButton(
                        onClick = {
                            if (recipient.isNotBlank()) {
                                viewModel.prepareWhatsAppDraft(recipient, "Call", isCall = true)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Call")
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Incoming Messages", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { viewModel.readLatestWhatsAppAloud() }) { Text("Read Latest") }
                    OutlinedButton(onClick = { viewModel.openSystemSettings("notifications") }) { Text("Access") }
                }
            }
        }
        if (incoming.isEmpty()) {
            item {
                Text(
                    "No recent WhatsApp notifications captured. Enable MAX WhatsApp Reader in Notification Access settings to allow reading aloud.",
                    color = MaxColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            items(incoming) { msg ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaxColors.SurfaceCard)
                        .padding(12.dp)
                ) {
                    Text(msg.sender, color = MaxColors.BlueAccent, fontWeight = FontWeight.SemiBold)
                    Text(msg.body, color = MaxColors.TextPrimary, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun SecurityGuardScreen(viewModel: MaxViewModel) {
    val armed by viewModel.isGuardArmed.collectAsStateWithLifecycle()
    val alarmActive by viewModel.isAlarmActive.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val events by viewModel.securityEvents.collectAsStateWithLifecycle()
    var sensitivity by remember(settings.antiTheftSensitivity) { mutableFloatStateOf(settings.antiTheftSensitivity) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Anti-Theft Siren Guard", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaxColors.SurfaceCard)
                    .border(
                        1.5.dp,
                        if (alarmActive || armed) MaxColors.RoseAlert else MaxColors.BorderGlow,
                        RoundedCornerShape(20.dp)
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        Icons.Rounded.Security,
                        contentDescription = null,
                        tint = if (armed) MaxColors.RoseAlert else MaxColors.BlueAccent
                    )
                    Text(
                        text = when {
                            alarmActive -> "ALERT ACTIVE — Siren Triggered!"
                            armed -> "Guard ARMED (Motion & Charger)"
                            else -> "Guard Standby"
                        },
                        color = MaxColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text("Detection Sensitivity: ${(sensitivity * 100).toInt()}%", color = MaxColors.TextSecondary, fontSize = 12.sp)
                Slider(
                    value = sensitivity,
                    onValueChange = { sensitivity = it },
                    onValueChangeFinished = { viewModel.updateAntiTheftSensitivity(sensitivity) },
                    valueRange = 0.2f..1.0f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { viewModel.toggleSecurityGuard() },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (armed) MaxColors.RoseAlert else MaxColors.PurplePrimary
                        )
                    ) {
                        Text(if (armed) "Disarm Guard" else "Arm Guard")
                    }
                    if (alarmActive) {
                        OutlinedButton(onClick = { viewModel.silenceSecurityAlarm() }) {
                            Text("Silence Siren")
                        }
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Local Event History", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { viewModel.clearSecurityHistory() }) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Clear")
                }
            }
        }
        if (events.isEmpty()) {
            item {
                Text("No security events recorded yet.", color = MaxColors.TextSecondary, fontSize = 12.sp)
            }
        } else {
            items(events, key = { it.id }) { ev ->
                val time = remember(ev.timestampMs) {
                    SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault()).format(Date(ev.timestampMs))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaxColors.SurfaceCard)
                        .padding(12.dp)
                ) {
                    Text(
                        "${ev.eventType} • $time",
                        color = if (ev.severity == "CRITICAL") MaxColors.RoseAlert else MaxColors.BlueAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(ev.description, color = MaxColors.TextPrimary, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun ScreenVisionScreen(viewModel: MaxViewModel) {
    val ocrText by viewModel.ocrResult.collectAsStateWithLifecycle()
    val snapshot by viewModel.screenSnapshot.collectAsStateWithLifecycle()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.runOcrOnImage(uri)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Screen Vision & Smart OCR", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Powered by on-device Google ML Kit OCR and user-authorized Accessibility Service.", color = MaxColors.TextSecondary, fontSize = 12.sp)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.captureScreenText() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Read Screen")
                }
                OutlinedButton(
                    onClick = { imagePicker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("OCR Image")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.scrollScreen("down") }, modifier = Modifier.weight(1f)) {
                    Text("Scroll Down")
                }
                OutlinedButton(onClick = { viewModel.scrollScreen("up") }, modifier = Modifier.weight(1f)) {
                    Text("Scroll Up")
                }
                OutlinedButton(onClick = { viewModel.openSystemSettings("accessibility") }, modifier = Modifier.weight(1f)) {
                    Text("Enable")
                }
            }
        }
        if (snapshot != null && snapshot!!.buttons.isNotEmpty()) {
            item {
                Text("Detected Buttons (${snapshot!!.buttons.size})", color = MaxColors.BlueAccent, fontWeight = FontWeight.SemiBold)
                Text(snapshot!!.buttons.joinToString(" • "), color = MaxColors.TextSecondary, fontSize = 12.sp)
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Recognized Text", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(
                    ocrText.ifBlank { "Tap 'Read Screen' or pick an image to run on-device OCR." },
                    color = MaxColors.TextSecondary,
                    fontSize = 13.sp
                )
                if (ocrText.isNotBlank()) {
                    Button(onClick = { viewModel.summarizeOcrText() }) {
                        Text("Summarize with MAX AI")
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceControlsScreen(viewModel: MaxViewModel) {
    val device by viewModel.deviceStatus.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refreshDeviceStatus() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Device Controls", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.FlashlightOn, contentDescription = null, tint = MaxColors.AmberWarn)
                        Text("Flashlight / Torch", color = MaxColors.TextPrimary)
                    }
                    Switch(checked = device.isTorchOn, onCheckedChange = { viewModel.toggleTorch(it) })
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = MaxColors.BlueAccent)
                        Text("Media Volume: ${device.mediaVolumePercent}%", color = MaxColors.TextPrimary)
                    }
                    Slider(
                        value = device.mediaVolumePercent / 100f,
                        onValueChange = { viewModel.setVolumePercent((it * 100).toInt()) }
                    )
                }

                Column {
                    Text("Screen Brightness: ${device.brightnessPercent}%", color = MaxColors.TextPrimary)
                    Slider(
                        value = device.brightnessPercent / 100f,
                        onValueChange = { viewModel.setBrightnessPercent((it * 100).toInt()) }
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.openWifiSettings() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Wifi, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Wi-Fi")
                }
                OutlinedButton(onClick = { viewModel.openBluetoothSettings() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Bluetooth")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.setAlarm(6, 0, "Morning Alarm") }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Alarm, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("6:00 AM Alarm")
                }
                OutlinedButton(onClick = { viewModel.openSystemSettings("general") }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Settings, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Settings")
                }
            }
        }
        item {
            Text("Quick Launch Apps", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.launchApp("YouTube") }, modifier = Modifier.weight(1f)) { Text("YouTube") }
                Button(onClick = { viewModel.launchApp("WhatsApp") }, modifier = Modifier.weight(1f)) { Text("WhatsApp") }
                Button(onClick = { viewModel.launchApp("Instagram") }, modifier = Modifier.weight(1f)) { Text("Instagram") }
            }
        }
    }
}

@Composable
fun PrivacySettingsScreen(viewModel: MaxViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var apiKeyInput by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(viewModel.privacyManager.hasGeminiApiKey()) }
    var pinInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Privacy & AI Settings", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaxColors.EmeraldOk)
                    Text(
                        if (hasKey) "Gemini API Key: Stored (Encrypted)" else "Gemini API Key: Not Set (Offline Mode)",
                        color = MaxColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Enter Gemini API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (apiKeyInput.isNotBlank()) {
                                viewModel.privacyManager.saveGeminiApiKey(apiKeyInput)
                                hasKey = true
                                apiKeyInput = ""
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Encrypted Key") }
                    OutlinedButton(
                        onClick = {
                            viewModel.privacyManager.clearGeminiApiKey()
                            hasKey = false
                        }
                    ) { Text("Remove") }
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrivacyToggleRow("Allow Cloud AI (Gemini)", settings.allowCloudAi) { viewModel.setAllowCloudAi(it) }
                PrivacyToggleRow("Save Conversation History", settings.saveConversationHistory) { viewModel.setSaveHistory(it) }
                PrivacyToggleRow("Continuous Conversation Mode", settings.continuousConversation) { viewModel.setContinuousConversation(it) }
                PrivacyToggleRow("Foreground 'Bolo Max' Indicator", settings.wakeWordEnabled) { viewModel.setWakeWordEnabled(it) }
                OutlinedButton(onClick = { viewModel.clearConversationHistory() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Delete All Conversation History")
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Emergency Stop PIN", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                    label = { Text("4–6 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(
                    onClick = {
                        if (pinInput.length >= 4) {
                            viewModel.privacyManager.saveEmergencyPinHash(pinInput)
                            pinInput = ""
                        }
                    }
                ) { Text("Save PIN Hash") }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .border(1.dp, MaxColors.BorderGlow, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text("Privacy & Cloud Disclosure", color = MaxColors.BlueAccent, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(viewModel.privacyManager.cloudDisclosureSummary(), color = MaxColors.TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PrivacyToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaxColors.TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
