package com.max.assistant.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val languageCode: String,
    val expression: String,
    val source: String,
    val timestampMs: Long
)

@Entity(tableName = "character_assets")
data class CharacterAssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val assetPath: String,
    val live2dModelJsonPath: String?,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val isDefault: Boolean,
    val hasVerifiedDependencies: Boolean,
    val dependencyNotes: String,
    val createdAtMs: Long
)

@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String,
    val description: String,
    val severity: String,
    val photoPath: String?,
    val timestampMs: Long
)

@Entity(tableName = "memory_notes")
data class MemoryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val key: String,
    val value: String,
    val updatedAtMs: Long
)
