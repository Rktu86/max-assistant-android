package com.max.assistant.ai

import com.max.assistant.BuildConfig
import com.max.assistant.domain.model.ChatMessage
import com.max.assistant.domain.model.MaxLanguage
import com.max.assistant.domain.model.PersonalityPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Module 1 & 10: Gemini Live WebSocket + REST AI Client.
 *
 * Uses the user's own Gemini API key stored encrypted in PrivacyManager.
 * - Uses current active models (default: `gemini-3.8-flash`, fallback: `gemini-3.5-flash-lite`,
 *   `gemini-flash-latest`, plus dynamic `/v1beta/models` lookup if HTTP 404 occurs).
 * - Sends the key via the `x-goog-api-key` header (compatible with both AI Studio
 *   service-account auth keys and standard keys).
 * - Never logs the API key or transmits data when cloud AI is disabled.
 */
class GeminiAiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var liveSocket: WebSocket? = null
    @Volatile
    private var cachedWorkingModel: String? = null

    sealed class AiResult {
        data class Success(val text: String, val model: String) : AiResult()
        data class Error(val message: String) : AiResult()
    }

    /**
     * Sends a contextual prompt to Gemini REST API (`generateContent`).
     * Automatically falls back to newer/available models if a model returns HTTP 404.
     */
    suspend fun generateReply(
        apiKey: String,
        userPrompt: String,
        history: List<ChatMessage>,
        personality: PersonalityPreset,
        language: MaxLanguage,
        screenContext: String? = null
    ): AiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext AiResult.Error("No Gemini API key configured.")
        }

        val payloadString = buildPayload(userPrompt, history, personality, language, screenContext)
        val candidates = buildList {
            cachedWorkingModel?.let { add(it) }
            add(BuildConfig.GEMINI_REST_MODEL)
            add("gemini-3.8-flash")
            add("gemini-3.5-flash-lite")
            add("gemini-flash-latest")
        }.distinct()

        var lastError = "Gemini API request failed."
        for (model in candidates) {
            when (val attempt = callGenerateContent(cleanKey, model, payloadString)) {
                is AttemptResult.Success -> {
                    cachedWorkingModel = model
                    return@withContext AiResult.Success(attempt.text, model)
                }
                is AttemptResult.NotFound -> {
                    lastError = attempt.message
                    continue
                }
                is AttemptResult.Failure -> {
                    return@withContext AiResult.Error(attempt.message)
                }
            }
        }

        // Last resort: discover an active generateContent model directly from the API.
        val discoveredModel = discoverFirstAvailableModel(cleanKey)
        if (discoveredModel != null && discoveredModel !in candidates) {
            when (val attempt = callGenerateContent(cleanKey, discoveredModel, payloadString)) {
                is AttemptResult.Success -> {
                    cachedWorkingModel = discoveredModel
                    return@withContext AiResult.Success(attempt.text, discoveredModel)
                }
                is AttemptResult.NotFound -> lastError = attempt.message
                is AttemptResult.Failure -> return@withContext AiResult.Error(attempt.message)
            }
        }

        AiResult.Error(lastError)
    }

    private sealed class AttemptResult {
        data class Success(val text: String) : AttemptResult()
        data class NotFound(val message: String) : AttemptResult()
        data class Failure(val message: String) : AttemptResult()
    }

    private fun callGenerateContent(
        apiKey: String,
        modelId: String,
        payloadString: String
    ): AttemptResult {
        val cleanModel = modelId.removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .post(payloadString.toRequestBody("application/json".toMediaType()))
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiMsg = extractApiErrorMessage(body)
                    return when (response.code) {
                        404 -> AttemptResult.NotFound(
                            "Model '$cleanModel' not found (HTTP 404).${formatDetail(apiMsg)}"
                        )
                        400, 401, 403 -> AttemptResult.Failure(
                            "Invalid or unauthorized Gemini API key (HTTP ${response.code}).${formatDetail(apiMsg)}"
                        )
                        429 -> AttemptResult.Failure(
                            "Gemini API rate limit reached (HTTP 429). Try again shortly."
                        )
                        else -> AttemptResult.Failure(
                            "Gemini API returned HTTP ${response.code} for '$cleanModel'.${formatDetail(apiMsg)}"
                        )
                    }
                }
                val root = json.parseToJsonElement(body).jsonObject
                val candidateText = root["candidates"]
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("parts")
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.trim()

                if (!candidateText.isNullOrBlank()) {
                    AttemptResult.Success(candidateText)
                } else {
                    AttemptResult.Failure("Gemini returned an empty response.")
                }
            }
        } catch (e: Exception) {
            AttemptResult.Failure(
                "Network unavailable or request failed: ${e.localizedMessage ?: "unknown error"}"
            )
        }
    }

    private fun discoverFirstAvailableModel(apiKey: String): String? {
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=100")
            .addHeader("x-goog-api-key", apiKey)
            .get()
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                val models = json.parseToJsonElement(body).jsonObject["models"]?.jsonArray ?: return null
                val supported = models.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val methods = obj["supportedGenerationMethods"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        .orEmpty()
                    if ("generateContent" in methods) name.removePrefix("models/") else null
                }
                // Prefer flash-lite / flash text models first.
                supported.firstOrNull { "flash" in it && "image" !in it && "tts" !in it && "audio" !in it }
                    ?: supported.firstOrNull { "gemini" in it && "embedding" !in it }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun buildPayload(
        userPrompt: String,
        history: List<ChatMessage>,
        personality: PersonalityPreset,
        language: MaxLanguage,
        screenContext: String?
    ): String {
        val systemInstruction = PersonalityEngine.buildSystemPrompt(personality, language)
        val contents = buildJsonArray {
            history.takeLast(8).forEach { msg ->
                add(
                    buildJsonObject {
                        put("role", if (msg.isUser) "user" else "model")
                        put(
                            "parts",
                            buildJsonArray {
                                add(buildJsonObject { put("text", msg.text) })
                            }
                        )
                    }
                )
            }
            val finalPrompt = if (!screenContext.isNullOrBlank()) {
                "Visible screen context:\n${screenContext.take(2500)}\n\nUser request: $userPrompt"
            } else {
                userPrompt
            }
            add(
                buildJsonObject {
                    put("role", "user")
                    put(
                        "parts",
                        buildJsonArray {
                            add(buildJsonObject { put("text", finalPrompt) })
                        }
                    )
                }
            )
        }

        val payload = buildJsonObject {
            put(
                "system_instruction",
                buildJsonObject {
                    put(
                        "parts",
                        buildJsonArray {
                            add(buildJsonObject { put("text", systemInstruction) })
                        }
                    )
                }
            )
            put("contents", contents)
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 320)
                }
            )
        }
        return payload.toString()
    }

    private fun extractApiErrorMessage(body: String): String {
        return try {
            json.parseToJsonElement(body)
                .jsonObject["error"]
                ?.jsonObject
                ?.get("message")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.trim()
                .orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun formatDetail(detail: String): String =
        if (detail.isNotBlank()) " $detail" else ""

    /**
     * Connects a real-time Gemini Live API bidirectional WebSocket session.
     */
    fun connectLiveSession(
        apiKey: String,
        personality: PersonalityPreset,
        language: MaxLanguage,
        onTextChunk: (String) -> Unit,
        onConnected: () -> Unit,
        onClosedOrError: (String) -> Unit
    ) {
        disconnectLiveSession()
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            onClosedOrError("Add your Gemini API key in Privacy Settings to start Live Voice.")
            return
        }

        val wsUrl =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=$cleanKey"
        val request = Request.Builder().url(wsUrl).build()

        liveSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = buildJsonObject {
                    put(
                        "setup",
                        buildJsonObject {
                            put("model", BuildConfig.GEMINI_LIVE_MODEL)
                            put(
                                "generation_config",
                                buildJsonObject {
                                    put(
                                        "response_modalities",
                                        JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive("TEXT")))
                                    )
                                }
                            )
                            put(
                                "system_instruction",
                                buildJsonObject {
                                    put(
                                        "parts",
                                        buildJsonArray {
                                            add(
                                                buildJsonObject {
                                                    put(
                                                        "text",
                                                        PersonalityEngine.buildSystemPrompt(personality, language)
                                                    )
                                                }
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    )
                }
                webSocket.send(setup.toString())
                onConnected()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val obj = json.parseToJsonElement(text) as? JsonObject ?: return
                    val parts = obj["serverContent"]
                        ?.jsonObject
                        ?.get("modelTurn")
                        ?.jsonObject
                        ?.get("parts")
                        ?.jsonArray ?: return
                    for (part in parts) {
                        val chunk = part.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                        if (!chunk.isNullOrEmpty()) {
                            onTextChunk(chunk)
                        }
                    }
                } catch (_: Exception) {
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onClosedOrError("Live session disconnected: ${t.localizedMessage ?: "error"}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onClosedOrError("Live session closed.")
            }
        })
    }

    fun sendLiveTextTurn(text: String): Boolean {
        val ws = liveSocket ?: return false
        val payload = buildJsonObject {
            put(
                "client_content",
                buildJsonObject {
                    put(
                        "turns",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("role", "user")
                                    put(
                                        "parts",
                                        buildJsonArray {
                                            add(buildJsonObject { put("text", text) })
                                        }
                                    )
                                }
                            )
                        }
                    )
                    put("turn_complete", true)
                }
            )
        }
        return ws.send(payload.toString())
    }

    fun disconnectLiveSession() {
        liveSocket?.close(1000, "User ended session")
        liveSocket = null
    }
}
