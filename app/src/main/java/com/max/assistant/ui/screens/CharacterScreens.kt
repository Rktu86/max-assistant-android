package com.max.assistant.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.max.assistant.character.CubismSdkBridge
import com.max.assistant.domain.model.CharacterExpression
import com.max.assistant.domain.model.MaxLanguage
import com.max.assistant.domain.model.PersonalityPreset
import com.max.assistant.ui.MaxViewModel
import com.max.assistant.ui.components.AnimatedCharacterStage
import com.max.assistant.ui.theme.MaxColors

@Composable
fun CharacterCustomizationScreen(
    viewModel: MaxViewModel,
    onNavigate: (String) -> Unit
) {
    val activeChar by viewModel.activeCharacter.collectAsStateWithLifecycle()
    val state by viewModel.assistantState.collectAsStateWithLifecycle()
    val expression by viewModel.expression.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val companionShowing by viewModel.isCompanionShowing.collectAsStateWithLifecycle()

    var scale by remember(activeChar?.id) { mutableFloatStateOf(activeChar?.scale ?: 1.0f) }
    var offsetX by remember(activeChar?.id) { mutableFloatStateOf(activeChar?.offsetX ?: 0f) }
    var offsetY by remember(activeChar?.id) { mutableFloatStateOf(activeChar?.offsetY ?: 0f) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Character Customization", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        item {
            AnimatedCharacterStage(
                character = activeChar?.copy(scale = scale, offsetX = offsetX, offsetY = offsetY),
                assistantState = state,
                expression = expression,
                audioLevel = audioLevel,
                height = 250.dp
            )
        }

        item {
            Text("Test Live Expressions", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CharacterExpression.entries) { expr ->
                    FilterChip(
                        selected = expression == expr,
                        onClick = { viewModel.triggerExpressionPreview(expr) },
                        label = { Text(expr.displayName, fontSize = 12.sp) }
                    )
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
                Text("Scale & Position", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text("Scale: ${"%.2f".format(scale)}x", color = MaxColors.TextSecondary, fontSize = 12.sp)
                Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.7f..1.6f)
                Text("Horizontal Offset: ${offsetX.toInt()} px", color = MaxColors.TextSecondary, fontSize = 12.sp)
                Slider(value = offsetX, onValueChange = { offsetX = it }, valueRange = -80f..80f)
                Text("Vertical Offset: ${offsetY.toInt()} px", color = MaxColors.TextSecondary, fontSize = 12.sp)
                Slider(value = offsetY, onValueChange = { offsetY = it }, valueRange = -80f..80f)
                Button(
                    onClick = {
                        activeChar?.let { viewModel.updateCharacterTransform(it.id, scale, offsetX, offsetY) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save Position & Size") }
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
                Text("Personality & Voice", color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PersonalityPreset.entries) { preset ->
                        FilterChip(
                            selected = settings.personality == preset,
                            onClick = { viewModel.setPersonality(preset) },
                            label = { Text(preset.displayName, fontSize = 12.sp) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MaxLanguage.entries) { lang ->
                        FilterChip(
                            selected = settings.language == lang,
                            onClick = { viewModel.setLanguage(lang) },
                            label = { Text(lang.displayName, fontSize = 12.sp) }
                        )
                    }
                }
                Text("Voice Speed: ${"%.2f".format(settings.speechRate)}x", color = MaxColors.TextSecondary, fontSize = 12.sp)
                Slider(value = settings.speechRate, onValueChange = { viewModel.setSpeechRate(it) }, valueRange = 0.7f..1.6f)
                Text("Voice Pitch: ${"%.2f".format(settings.speechPitch)}", color = MaxColors.TextSecondary, fontSize = 12.sp)
                Slider(value = settings.speechPitch, onValueChange = { viewModel.setSpeechPitch(it) }, valueRange = 0.7f..1.5f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Floating Companion Overlay", color = MaxColors.TextPrimary)
                    Switch(checked = companionShowing, onCheckedChange = { viewModel.toggleFloatingCompanion() })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onNavigate("upload") }, modifier = Modifier.weight(1f)) {
                        Text("Upload Character")
                    }
                    OutlinedButton(onClick = { onNavigate("library") }, modifier = Modifier.weight(1f)) {
                        Text("Model Library")
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterUploadScreen(
    viewModel: MaxViewModel,
    onNavigate: (String) -> Unit
) {
    var customName by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.importCharacterImage(uri, customName.ifBlank { "My Anime Character" })
            customName = ""
        }
    }

    val modelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLive2DModel(uri, customName.ifBlank { "Live2D Model" })
            customName = ""
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Upload Character", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "Import PNG, JPG, JPEG, WebP, transparent PNG, or a Live2D .model3.json package.",
                color = MaxColors.TextSecondary,
                fontSize = 13.sp
            )
        }

        item {
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("Character Name (optional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        item {
            Button(
                onClick = { imagePicker.launch("image/*") },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaxColors.PurplePrimary),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Select Character Image from Gallery")
            }
        }

        item {
            OutlinedButton(
                onClick = { modelPicker.launch(arrayOf("application/json", "*/*")) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import Live2D .model3.json Package")
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .border(1.dp, MaxColors.BorderGlow, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Animation Notes", color = MaxColors.BlueAccent, fontWeight = FontWeight.SemiBold)
                Text(
                    "• Static PNG/JPG/WebP uploads automatically receive floating motion, breathing scale, glow aura, gaze parallax, and state reactions.",
                    color = MaxColors.TextSecondary,
                    fontSize = 12.sp
                )
                Text(
                    "• Independent blinking, layered hair physics, and full lip-sync require a rigged Live2D model (.moc3 + textures + .model3.json) plus the official Live2DCubismCore.aar.",
                    color = MaxColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { onNavigate("library") }) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Character & Live2D Library")
                }
            }
        }
    }
}

@Composable
fun Live2DLibraryScreen(viewModel: MaxViewModel) {
    val characters by viewModel.characters.collectAsStateWithLifecycle()
    val sdkStatus = remember { CubismSdkBridge.engineStatusSummary() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaxColors.DeepSpace),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Live2D Model Library", color = MaxColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaxColors.SurfaceCard)
                    .border(1.dp, MaxColors.BlueAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Text(sdkStatus, color = MaxColors.TextSecondary, fontSize = 12.sp)
            }
        }

        items(characters, key = { it.id }) { profile ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaxColors.SurfaceCard)
                    .border(
                        width = if (profile.isDefault) 1.5.dp else 1.dp,
                        color = if (profile.isDefault) MaxColors.PurplePrimary else MaxColors.BorderGlow,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable { viewModel.setDefaultCharacter(profile.id) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(profile.name, color = MaxColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(profile.type.name.replace("_", " "), color = MaxColors.BlueAccent, fontSize = 11.sp)
                    if (profile.dependencyNotes.isNotBlank()) {
                        Text(profile.dependencyNotes, color = MaxColors.TextSecondary, fontSize = 11.sp)
                    }
                }
                if (profile.isDefault) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = MaxColors.EmeraldOk)
                }
                if (profile.id != "default_max_silver") {
                    IconButton(onClick = { viewModel.deleteCharacter(profile) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaxColors.RoseAlert)
                    }
                }
            }
        }
    }
}
