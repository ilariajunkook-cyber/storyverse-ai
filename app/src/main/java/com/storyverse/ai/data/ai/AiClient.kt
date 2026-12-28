package com.storyverse.ai.data.ai

import com.storyverse.ai.data.db.ProviderProfile
import com.storyverse.ai.data.prefs.SecretBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiException(message: String) : Exception(message)

@Serializable
data class ApiMessage(val role: String, val content: String)

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ApiMessage>,
    val temperature: Double = 0.8,
    @SerialName("max_tokens") val maxTokens: Int = 2048,
    val stream: Boolean = false
)

@Serializable
data class ChatChoice(val message: ApiMessage? = null)

@Serializable
data class ApiErrorBody(val message: String? = null, val code: String? = null, val type: String? = null)

@Serializable
data class ChatResponse(
    val choices: List<ChatChoice> = emptyList(),
    val error: ApiErrorBody? = null
)

fun isLocalEndpoint(baseUrl: String): Boolean {
    val b = baseUrl.lowercase()
    return b.contains("localhost") || b.contains("127.0.0.1") ||
        b.contains("10.0.2.2") || b.contains("192.168.") || b.contains("0.0.0.0")
}

fun isProviderReady(provider: ProviderProfile): Boolean {
    if (provider.baseUrl.isBlank() || provider.model.isBlank()) return false
    return SecretBox.decrypt(provider.apiKeyEnc).isNotBlank() || isLocalEndpoint(provider.baseUrl)
}

/**
 * Minimal OpenAI-compatible chat completions client. Works with Gemini's OpenAI endpoint,
 * Groq, OpenRouter free models, OpenAI and local servers (Ollama, LM Studio, ...).
 */
class AiClient {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun chat(
        provider: ProviderProfile,
        messages: List<ApiMessage>,
        maxTokens: Int = 2048,
        temperature: Double = 0.8
    ): String = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.trim().trimEnd('/')
        if (base.isEmpty()) throw AiException("Base URL is empty")
        if (provider.model.isBlank()) throw AiException("Model is empty")
        val apiKey = SecretBox.decrypt(provider.apiKeyEnc).trim()

        val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val payload = json.encodeToString(
            ChatRequest(
                model = provider.model.trim(),
                messages = messages,
                temperature = temperature,
                maxTokens = maxTokens
            )
        )

        val builder = Request.Builder()
            .url(endpoint)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Accept", "application/json")

        if (apiKey.isNotBlank()) {
            builder.header("Authorization", "Bearer $apiKey")
        }
        if (base.contains("openrouter.ai")) {
            builder.header("HTTP-Referer", "https://storyverse.ai")
            builder.header("X-Title", "StoryVerse AI")
        }

        val response = try {
            http.newCall(builder.build()).execute()
        } catch (e: IOException) {
            throw AiException("network error: ${e.message ?: e.javaClass.simpleName}")
        }

        response.use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val parsed = runCatching { json.decodeFromString<ChatResponse>(body) }.getOrNull()
                val apiMessage = parsed?.error?.message
                val detail = apiMessage?.takeIf { it.isNotBlank() } ?: body.take(400).ifBlank { res.message }
                throw AiException("HTTP ${res.code}: $detail")
            }
            val parsed = try {
                json.decodeFromString<ChatResponse>(body)
            } catch (e: Exception) {
                throw AiException("unexpected response: ${body.take(300)}")
            }
            val content = parsed.choices.firstOrNull()?.message?.content?.trim().orEmpty()
            if (content.isEmpty()) {
                throw AiException(parsed.error?.message ?: "empty response from provider")
            }
            content
        }
    }
}
