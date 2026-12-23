package com.max.assistant.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_messages ORDER BY timestampMs ASC LIMIT :limit")
    fun observeMessages(limit: Int = 200): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_messages ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int = 12): List<ConversationMessageEntity>

    @Insert
    suspend fun insert(entity: ConversationMessageEntity): Long

    @Query("DELETE FROM conversation_messages")
    suspend fun clearAll()
}

@Dao
interface CharacterDao {
    @Query("SELECT * FROM character_assets ORDER BY isDefault DESC, createdAtMs DESC")
    fun observeCharacters(): Flow<List<CharacterAssetEntity>>

    @Query("SELECT * FROM character_assets WHERE isDefault = 1 LIMIT 1")
    fun observeDefaultCharacter(): Flow<CharacterAssetEntity?>

    @Query("SELECT * FROM character_assets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CharacterAssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CharacterAssetEntity)

    @Query("UPDATE character_assets SET isDefault = 0")
    suspend fun clearDefaultFlags()

    @Query("UPDATE character_assets SET isDefault = 1 WHERE id = :id")
    suspend fun markDefault(id: String)

    @Transaction
    suspend fun setDefaultCharacter(id: String) {
        clearDefaultFlags()
        markDefault(id)
    }

    @Query("UPDATE character_assets SET scale = :scale, offsetX = :offsetX, offsetY = :offsetY WHERE id = :id")
    suspend fun updateTransform(id: String, scale: Float, offsetX: Float, offsetY: Float)

    @Query("DELETE FROM character_assets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SecurityEventDao {
    @Query("SELECT * FROM security_events ORDER BY timestampMs DESC LIMIT :limit")
    fun observeEvents(limit: Int = 100): Flow<List<SecurityEventEntity>>

    @Insert
    suspend fun insert(entity: SecurityEventEntity): Long

    @Query("DELETE FROM security_events")
    suspend fun clearAll()
}

@Dao
interface MemoryNoteDao {
    @Query("SELECT * FROM memory_notes ORDER BY updatedAtMs DESC")
    fun observeNotes(): Flow<List<MemoryNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: MemoryNoteEntity)

    @Query("DELETE FROM memory_notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memory_notes")
    suspend fun clearAll()
}
