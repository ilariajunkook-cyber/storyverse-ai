package com.storyverse.ai.data.ai

import android.util.Base64
import com.storyverse.ai.data.db.ProviderProfile
import com.storyverse.ai.data.prefs.SecretBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class ImageException(message: String) : Exception(message)

class ImageGenerator {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun generatePollinations(prompt: String, outFile: File): File = withContext(Dispatchers.IO) {
        if (prompt.isBlank()) throw ImageException("empty prompt")
        val encoded = URLEncoder.encode(prompt.trim(), "UTF-8").replace("+", "%20")
        val seed = Random.nextInt(1, 1_000_000)
        val url = "https://image.pollinations.ai/prompt/$encoded?width=1024&height=1024&nologo=true&seed=$seed"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "image/*")
            .get()
            .build()
        val response = try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw ImageException("network error: ${e.message ?: e.javaClass.simpleName}")
        }
        response.use { res ->
            if (!res.isSuccessful) throw ImageException("HTTP ${res.code}")
            val contentType = res.header("Content-Type").orEmpty().lowercase()
            val bytes = res.body?.bytes() ?: throw ImageException("empty response")
            if (bytes.isEmpty()) throw ImageException("empty image")
            if (contentType.contains("json") || contentType.contains("html")) {
                throw ImageException("unexpected response: ${String(bytes).take(200)}")
            }
            writeBytes(outFile, bytes)
        }
    }

    suspend fun generateWithProvider(provider: ProviderProfile, prompt: String, outFile: File): File = withContext(Dispatchers.IO) {
        if (prompt.isBlank()) throw ImageException("empty prompt")
        val base = provider.baseUrl.trim().trimEnd('/')
        if (base.isEmpty()) throw ImageException("Base URL is empty")
        if (provider.model.isBlank()) throw ImageException("model is empty")
        val apiKey = SecretBox.decrypt(provider.apiKeyEnc).trim()
        if (apiKey.isEmpty() && !isLocalEndpoint(base)) throw ImageException("API key is missing")
        val endpoint = if (base.endsWith("/images/generations")) base else "$base/images/generations"
        val payload = buildJsonObject {
            put("model", provider.model.trim())
            put("prompt", prompt.trim())
            put("n", 1)
            put("size", "1024x1024")
        }.toString()
        val builder = Request.Builder()
            .url(endpoint)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Accept", "application/json")
        if (apiKey.isNotBlank()) builder.header("Authorization", "Bearer $apiKey")

        val response = try {
            http.newCall(builder.build()).execute()
        } catch (e: IOException) {
            throw ImageException("network error: ${e.message ?: e.javaClass.simpleName}")
        }
        response.use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw ImageException("HTTP ${res.code}: ${body.take(300).ifBlank { res.message }}")
            }
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                ?: throw ImageException("unexpected response: ${body.take(200)}")
            val first = root["data"]?.jsonArray?.firstOrNull()?.jsonObject
                ?: throw ImageException("no image data in response: ${body.take(200)}")
            val b64 = first["b64_json"]?.jsonPrimitive?.contentOrNull
            val url = first["url"]?.jsonPrimitive?.contentOrNull
            when {
                !b64.isNullOrBlank() -> {
                    val bytes = try {
                        Base64.decode(b64, Base64.DEFAULT)
                    } catch (e: Exception) {
                        throw ImageException("invalid base64 image")
                    }
                    if (bytes.isEmpty()) throw ImageException("empty image")
                    writeBytes(outFile, bytes)
                }
                !url.isNullOrBlank() -> {
                    val imageReq = Request.Builder().url(url).header("Accept", "image/*").get().build()
                    val imageRes = try {
                        http.newCall(imageReq).execute()
                    } catch (e: IOException) {
                        throw ImageException("network error: ${e.message ?: e.javaClass.simpleName}")
                    }
                    imageRes.use { r ->
                        if (!r.isSuccessful) throw ImageException("HTTP ${r.code} downloading image")
                        val bytes = r.body?.bytes() ?: throw ImageException("empty image")
                        if (bytes.isEmpty()) throw ImageException("empty image")
                        writeBytes(outFile, bytes)
                    }
                }
                else -> throw ImageException("response has no b64_json or url")
            }
        }
    }

    private fun writeBytes(outFile: File, bytes: ByteArray): File {
        outFile.parentFile?.mkdirs()
        val tmp = File(outFile.parentFile, outFile.name + ".part")
        tmp.writeBytes(bytes)
        if (outFile.exists()) outFile.delete()
        if (!tmp.renameTo(outFile)) {
            tmp.copyTo(outFile, overwrite = true)
            tmp.delete()
        }
        return outFile
    }
}
