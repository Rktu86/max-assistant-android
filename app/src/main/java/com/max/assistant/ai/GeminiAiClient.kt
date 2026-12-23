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
 * Never logs the API key or transmits data when cloud AI is disabled.
 */
class GeminiAiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private var liveSocket: WebSocket? = null

    sealed class AiResult {
        data class Success(val text: String, val model: String) : AiResult()
        data class Error(val message: String) : AiResult()
    }

    /**
     * Sends a contextual prompt to Gemini REST API (`generateContent`).
     */
    suspend fun generateReply(
        apiKey: String,
        userPrompt: String,
        history: List<ChatMessage>,
        personality: PersonalityPreset,
        language: MaxLanguage,
        screenContext: String? = null
    ): AiResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext AiResult.Error("No Gemini API key configured.")
        }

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

        val url =
            "https://generativelanguage.googleapis.com/v1beta/models/${BuildConfig.GEMINI_REST_MODEL}:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return@withContext try {
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val friendly = when (response.code) {
                        400, 401, 403 -> "Invalid or unauthorized Gemini API key (HTTP ${response.code})."
                        429 -> "Gemini API rate limit reached. Try again shortly."
                        else -> "Gemini API returned HTTP ${response.code}."
                    }
                    AiResult.Error(friendly)
                } else {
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
                        AiResult.Success(candidateText, BuildConfig.GEMINI_REST_MODEL)
                    } else {
                        AiResult.Error("Gemini returned an empty response.")
                    }
                }
            }
        } catch (e: Exception) {
            AiResult.Error("Network unavailable or request failed: ${e.localizedMessage ?: "unknown error"}")
        }
    }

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
        if (apiKey.isBlank()) {
            onClosedOrError("Add your Gemini API key in Privacy Settings to start Live Voice.")
            return
        }

        val wsUrl =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=$apiKey"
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
