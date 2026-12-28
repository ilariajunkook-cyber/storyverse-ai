package com.storyverse.ai.data.voice

import com.storyverse.ai.data.ai.isLocalEndpoint
import com.storyverse.ai.data.db.ProviderProfile
import com.storyverse.ai.data.prefs.SecretBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class TtsException(message: String) : Exception(message)

/**
 * OpenAI-compatible text-to-speech client:
 * POST {baseUrl}/audio/speech with JSON {model, input, voice, response_format: "wav"}
 * and an Authorization: Bearer key header.
 *
 * Works with Groq (canopylabs/orpheus models, 200 characters per request, so long
text is split at sentence boundaries and the WAV parts are joined), Pollinations
(gen.pollinations.ai, model openai/tts-1) and OpenAI TTS.
 */
class TtsClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun synthesize(
        provider: ProviderProfile,
        text: String,
        outFile: File,
        voiceOverride: String? = null
    ): File = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) throw TtsException("empty_text")
        val base = provider.baseUrl.trim().trimEnd('/')
        if (base.isEmpty()) throw TtsException("Base URL is empty")
        if (provider.model.isBlank()) throw TtsException("model is empty")
        val apiKey = SecretBox.decrypt(provider.apiKeyEnc).trim()
        if (apiKey.isEmpty() && !isLocalEndpoint(base)) throw TtsException("API key is missing")
        val defaultVoice = provider.voice.trim()
        val voice = voiceOverride?.trim()?.takeIf { it.isNotEmpty() } ?: defaultVoice
        if (voice.isEmpty()) throw TtsException("voice is empty")

        val maxChars = if (base.contains("groq.com", ignoreCase = true)) GROQ_CHAR_LIMIT else DEFAULT_CHAR_LIMIT
        val chunks = splitText(cleanText, maxChars)
        outFile.parentFile?.mkdirs()
        val tmpDir = File(outFile.parentFile, "tts_tmp_${System.nanoTime()}")
        tmpDir.mkdirs()
        try {
            val parts = ArrayList<File>(chunks.size)
            chunks.forEachIndexed { index, chunk ->
                val part = File(tmpDir, "part_$index.wav")
                requestSpeech(base, apiKey, provider.model.trim(), voice, chunk, part)
                parts.add(part)
            }
            if (parts.size == 1) {
                if (outFile.exists()) outFile.delete()
                if (!parts[0].renameTo(outFile)) {
                    parts[0].copyTo(outFile, overwrite = true)
                }
            } else {
                if (!WavUtils.joinWavs(parts, outFile)) throw TtsException("could not join audio chunks")
            }
            outFile
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    private fun requestSpeech(base: String, apiKey: String, model: String, voice: String, text: String, outFile: File) {
        val endpoint = if (base.endsWith("/audio/speech")) base else "$base/audio/speech"
        val payload = buildJsonObject {
            put("model", model)
            put("input", text)
            put("voice", voice)
            put("response_format", "wav")
        }.toString()
        val builder = Request.Builder()
            .url(endpoint)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Accept", "audio/wav, audio/*, application/json")
        if (apiKey.isNotBlank()) builder.header("Authorization", "Bearer $apiKey")
        val response = try {
            http.newCall(builder.build()).execute()
        } catch (e: IOException) {
            throw TtsException("network error: " + (e.message ?: e.javaClass.simpleName))
        }
        response.use { res ->
            val contentType = res.header("Content-Type").orEmpty().lowercase()
            if (!res.isSuccessful) {
                val body = res.body?.string().orEmpty()
                throw TtsException(errorDetail(res.code, body, res.message))
            }
            val bytes = res.body?.bytes() ?: throw TtsException("empty response")
            if (bytes.isEmpty()) throw TtsException("empty audio")
            if (contentType.contains("json") || contentType.contains("html")) {
                throw TtsException("unexpected response: " + String(bytes).take(200))
            }
            outFile.parentFile?.mkdirs()
            outFile.writeBytes(bytes)
            if (WavUtils.info(outFile) == null) {
                outFile.delete()
                throw TtsException("provider did not return WAV audio")
            }
        }
    }

    private fun errorDetail(code: Int, body: String, fallback: String): String {
        val parsed: String? = runCatching {
            val root = json.parseToJsonElement(body).jsonObject
            val err = root["error"]
            when {
                err == null -> null
                err is JsonPrimitive -> err.contentOrNull
                else -> err.jsonObject["message"]?.jsonPrimitive?.contentOrNull
            }
        }.getOrNull()
        val detail: CharSequence = parsed?.takeIf { it.isNotBlank() } ?: body.take(300).ifBlank { fallback }
        return "HTTP $code: $detail"
    }

    private fun splitText(text: String, maxChars: Int): List<String> {
        val clean = text.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim()
        if (clean.length <= maxChars) return listOf(clean)
        val sentences = splitSentences(clean)
        val chunks = ArrayList<String>()
        val sb = StringBuilder()
        for (sentence in sentences) {
            val pieces = if (sentence.length > maxChars) hardSplit(sentence, maxChars) else listOf(sentence)
            for (piece in pieces) {
                if (sb.isEmpty()) {
                    sb.append(piece)
                } else if (sb.length + 1 + piece.length <= maxChars) {
                    sb.append(' ').append(piece)
                } else {
                    chunks.add(sb.toString().trim())
                    sb.setLength(0)
                    sb.append(piece)
                }
            }
        }
        if (sb.isNotEmpty()) chunks.add(sb.toString().trim())
        val filtered = chunks.filter { it.isNotEmpty() }
        return if (filtered.isEmpty()) listOf(clean.take(maxChars)) else filtered
    }

    private fun splitSentences(text: String): List<String> {
        val result = ArrayList<String>()
        val sb = StringBuilder()
        for (ch in text) {
            sb.append(ch)
            if (ch == '.' || ch == '!' || ch == '?' || ch == '\u061F' || ch == '\u2026' || ch == ':' || ch == ';') {
                val s = sb.toString().trim()
                if (s.isNotEmpty()) result.add(s)
                sb.setLength(0)
            }
        }
        val rest = sb.toString().trim()
        if (rest.isNotEmpty()) result.add(rest)
        return result
    }

    private fun hardSplit(text: String, maxChars: Int): List<String> {
        val parts = ArrayList<String>()
        var rest = text.trim()
        while (rest.length > maxChars) {
            var cut = rest.lastIndexOf(' ', maxChars)
            if (cut <= 0) cut = maxChars
            val head = rest.substring(0, cut).trim()
            if (head.isNotEmpty()) parts.add(head)
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) parts.add(rest)
        return parts
    }

    companion object {
        const val GROQ_CHAR_LIMIT = 200
        const val DEFAULT_CHAR_LIMIT = 1800
    }
}
