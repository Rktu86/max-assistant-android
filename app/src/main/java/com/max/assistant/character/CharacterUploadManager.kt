package com.max.assistant.character

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.max.assistant.data.local.CharacterAssetEntity
import com.max.assistant.data.local.CharacterDao
import com.max.assistant.domain.model.CharacterProfile
import com.max.assistant.domain.model.CharacterType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Module 8: Manual Character Upload & Personal Character Library Manager.
 *
 * Supports:
 * - Importing PNG, JPG, JPEG, WebP, and transparent PNG from Android Gallery.
 * - Importing & validating `.model3.json` Live2D packages.
 * - Default character switching, scale/position transforms, and deletion.
 */
class CharacterUploadManager(
    private val context: Context,
    private val characterDao: CharacterDao
) {
    private val characterDir = File(context.filesDir, "characters").apply { mkdirs() }
    private val live2dDir = File(context.filesDir, "live2d_models").apply { mkdirs() }

    val charactersFlow: Flow<List<CharacterProfile>> = characterDao.observeCharacters().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureDefaultCharacterSeeded() {
        if (characterDao.getById(DEFAULT_CHARACTER_ID) == null) {
            characterDao.upsert(
                CharacterAssetEntity(
                    id = DEFAULT_CHARACTER_ID,
                    name = "MAX (Silver / Purple)",
                    type = CharacterType.DEFAULT_BUILTIN.name,
                    assetPath = "",
                    live2dModelJsonPath = null,
                    scale = 1.0f,
                    offsetX = 0f,
                    offsetY = 0f,
                    isDefault = true,
                    hasVerifiedDependencies = true,
                    dependencyNotes = "Default animated anime companion inspired by silver-hair / purple-eye design.",
                    createdAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun importStaticImage(uri: Uri, displayName: String): Result<CharacterProfile> =
        withContext(Dispatchers.IO) {
            try {
                val id = "img_${UUID.randomUUID().toString().take(8)}"
                val mime = context.contentResolver.getType(uri).orEmpty()
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "png"
                val safeExt = if (ext.lowercase() in setOf("png", "jpg", "jpeg", "webp")) ext.lowercase() else "png"
                val dest = File(characterDir, "$id.$safeExt")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext Result.failure(IllegalStateException("Could not open selected image."))

                val entity = CharacterAssetEntity(
                    id = id,
                    name = displayName.ifBlank { "Custom Character" },
                    type = CharacterType.STATIC_IMAGE.name,
                    assetPath = dest.absolutePath,
                    live2dModelJsonPath = null,
                    scale = 1.0f,
                    offsetX = 0f,
                    offsetY = 0f,
                    isDefault = false,
                    hasVerifiedDependencies = true,
                    dependencyNotes = "Static image with floating, breathing, glow & reaction animation. Independent blinking and lip sync require layered Live2D rigging.",
                    createdAtMs = System.currentTimeMillis()
                )
                characterDao.upsert(entity)
                Result.success(entity.toDomain())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun importLive2DModelJson(uri: Uri, displayName: String): Result<CharacterProfile> =
        withContext(Dispatchers.IO) {
            try {
                val id = "l2d_${UUID.randomUUID().toString().take(8)}"
                val modelFolder = File(live2dDir, id).apply { mkdirs() }
                val modelJsonFile = File(modelFolder, "model.model3.json")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    modelJsonFile.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext Result.failure(IllegalStateException("Could not read .model3.json file."))

                val validation = Live2DModelValidator.validateModelFile(modelJsonFile)
                val notes = if (validation.isValid) {
                    "Verified Live2D package (${validation.textures.size} texture(s), ${validation.motions.size} motion(s), ${validation.expressions.size} expression(s))."
                } else {
                    "Missing dependencies: ${validation.missingFiles.joinToString(", ")}. Place companion files in ${modelFolder.name}/ before native rendering."
                }

                val entity = CharacterAssetEntity(
                    id = id,
                    name = displayName.ifBlank { validation.modelName },
                    type = CharacterType.LIVE2D_PACKAGE.name,
                    assetPath = modelFolder.absolutePath,
                    live2dModelJsonPath = modelJsonFile.absolutePath,
                    scale = 1.0f,
                    offsetX = 0f,
                    offsetY = 0f,
                    isDefault = false,
                    hasVerifiedDependencies = validation.isValid,
                    dependencyNotes = notes,
                    createdAtMs = System.currentTimeMillis()
                )
                characterDao.upsert(entity)
                Result.success(entity.toDomain())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun setDefault(id: String) {
        characterDao.setDefaultCharacter(id)
    }

    suspend fun updateTransform(id: String, scale: Float, offsetX: Float, offsetY: Float) {
        characterDao.updateTransform(id, scale.coerceIn(0.6f, 1.8f), offsetX, offsetY)
    }

    suspend fun deleteCharacter(profile: CharacterProfile) = withContext(Dispatchers.IO) {
        if (profile.id == DEFAULT_CHARACTER_ID) return@withContext
        if (profile.assetPath.isNotBlank()) {
            val file = File(profile.assetPath)
            if (file.exists()) file.deleteRecursively()
        }
        characterDao.deleteById(profile.id)
        if (profile.isDefault) {
            characterDao.setDefaultCharacter(DEFAULT_CHARACTER_ID)
        }
    }

    private fun CharacterAssetEntity.toDomain(): CharacterProfile = CharacterProfile(
        id = id,
        name = name,
        type = CharacterType.entries.find { it.name == type } ?: CharacterType.STATIC_IMAGE,
        assetPath = assetPath,
        live2dModelJsonPath = live2dModelJsonPath,
        scale = scale,
        offsetX = offsetX,
        offsetY = offsetY,
        isDefault = isDefault,
        hasVerifiedDependencies = hasVerifiedDependencies,
        dependencyNotes = dependencyNotes,
        createdAtMs = createdAtMs
    )

    companion object {
        const val DEFAULT_CHARACTER_ID = "default_max_silver"
    }
}
