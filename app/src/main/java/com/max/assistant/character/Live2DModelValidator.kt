package com.max.assistant.character

import com.max.assistant.domain.model.Live2DValidationResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * Module 8: Validates Live2D `.model3.json` packages before import so broken or
 * incomplete models fail cleanly with exact missing dependency names.
 */
object Live2DModelValidator {

    private val json = Json { ignoreUnknownKeys = true }

    fun validateModelFile(modelJsonFile: File): Live2DValidationResult {
        if (!modelJsonFile.exists() || !modelJsonFile.isFile) {
            return Live2DValidationResult(
                isValid = false,
                modelName = modelJsonFile.nameWithoutExtension,
                modelJsonPath = modelJsonFile.absolutePath,
                moc3Path = null,
                textures = emptyList(),
                motions = emptyList(),
                expressions = emptyList(),
                physicsPath = null,
                missingFiles = listOf(modelJsonFile.name)
            )
        }

        val baseDir = modelJsonFile.parentFile ?: File(".")
        val missing = mutableListOf<String>()
        var moc3: String? = null
        val textures = mutableListOf<String>()
        val motions = mutableListOf<String>()
        val expressions = mutableListOf<String>()
        var physics: String? = null

        return try {
            val root = json.parseToJsonElement(modelJsonFile.readText()).jsonObject
            val refs = root["FileReferences"]?.jsonObject

            moc3 = refs?.get("Moc")?.jsonPrimitive?.contentOrNull
            if (moc3.isNullOrBlank()) {
                missing.add("FileReferences.Moc (.moc3)")
            } else if (!File(baseDir, moc3).exists()) {
                missing.add(moc3)
            }

            refs?.get("Textures")?.jsonArray?.forEach { elem ->
                val rel = elem.jsonPrimitive.contentOrNull ?: return@forEach
                textures.add(rel)
                if (!File(baseDir, rel).exists()) missing.add(rel)
            }
            if (textures.isEmpty()) missing.add("Textures (at least 1 PNG)")

            physics = refs?.get("Physics")?.jsonPrimitive?.contentOrNull
            if (!physics.isNullOrBlank() && !File(baseDir, physics).exists()) {
                missing.add(physics)
            }

            refs?.get("Expressions")?.jsonArray?.forEach { expr ->
                val rel = expr.jsonObject["File"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                expressions.add(rel)
                if (!File(baseDir, rel).exists()) missing.add(rel)
            }

            refs?.get("Motions")?.jsonObject?.values?.forEach { groupArray ->
                groupArray.jsonArray.forEach { motionObj ->
                    val rel = motionObj.jsonObject["File"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                    motions.add(rel)
                    if (!File(baseDir, rel).exists()) missing.add(rel)
                }
            }

            Live2DValidationResult(
                isValid = missing.isEmpty(),
                modelName = modelJsonFile.name.removeSuffix(".model3.json"),
                modelJsonPath = modelJsonFile.absolutePath,
                moc3Path = moc3,
                textures = textures,
                motions = motions,
                expressions = expressions,
                physicsPath = physics,
                missingFiles = missing.distinct()
            )
        } catch (e: Exception) {
            Live2DValidationResult(
                isValid = false,
                modelName = modelJsonFile.nameWithoutExtension,
                modelJsonPath = modelJsonFile.absolutePath,
                moc3Path = null,
                textures = emptyList(),
                motions = emptyList(),
                expressions = emptyList(),
                physicsPath = null,
                missingFiles = listOf("Invalid .model3.json: ${e.message}")
            )
        }
    }
}
