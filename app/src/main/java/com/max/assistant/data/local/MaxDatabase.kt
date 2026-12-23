package com.max.assistant.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationMessageEntity::class,
        CharacterAssetEntity::class,
        SecurityEventEntity::class,
        MemoryNoteEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MaxDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun characterDao(): CharacterDao
    abstract fun securityEventDao(): SecurityEventDao
    abstract fun memoryNoteDao(): MemoryNoteDao

    companion object {
        @Volatile
        private var instance: MaxDatabase? = null

        fun getInstance(context: Context): MaxDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MaxDatabase::class.java,
                    "max_assistant.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
        }
    }
}
