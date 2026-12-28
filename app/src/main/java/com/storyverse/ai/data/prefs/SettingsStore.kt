package com.storyverse.ai.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.IOException

// Free, OpenAI-compatible defaults. Google Gemini has a free tier with an API key
// from Google AI Studio. The user can change every field in Settings.
const val DEFAULT_PROVIDER_NAME = "Google Gemini (free tier)"
const val DEFAULT_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/openai"
const val DEFAULT_MODEL = "gemini-2.0-flash"

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "storyverse_settings")

data class AppSettings(
    val providerName: String = DEFAULT_PROVIDER_NAME,
    val baseUrl: String = DEFAULT_BASE_URL,
    val model: String = DEFAULT_MODEL,
    val apiKey: String = "",
    val language: String = "ar",
    val themeMode: String = "system",
    val imageSource: String = "pollinations",
    val ttsSource: String = "ai"
) {
    val isLocalEndpoint: Boolean
        get() {
            val b = baseUrl.lowercase()
            return b.contains("localhost") || b.contains("127.0.0.1") ||
                b.contains("10.0.2.2") || b.contains("192.168.") || b.contains("0.0.0.0")
        }

    val isProviderReady: Boolean
        get() {
            if (baseUrl.isBlank() || model.isBlank()) return false
            return apiKey.isNotBlank() || isLocalEndpoint
        }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val PROVIDER_NAME = stringPreferencesKey("provider_name")
        val BASE_URL = stringPreferencesKey("base_url")
        val MODEL = stringPreferencesKey("model")
        val API_KEY_ENC = stringPreferencesKey("api_key_enc")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme_mode")
        val IMAGE_SOURCE = stringPreferencesKey("image_source")
        val TTS_SOURCE = stringPreferencesKey("tts_source")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppSettings(
                providerName = p[Keys.PROVIDER_NAME] ?: DEFAULT_PROVIDER_NAME,
                baseUrl = p[Keys.BASE_URL] ?: DEFAULT_BASE_URL,
                model = p[Keys.MODEL] ?: DEFAULT_MODEL,
                apiKey = SecretBox.decrypt(p[Keys.API_KEY_ENC] ?: ""),
                language = p[Keys.LANGUAGE] ?: "ar",
                themeMode = p[Keys.THEME] ?: "system",
                imageSource = p[Keys.IMAGE_SOURCE] ?: "pollinations",
                ttsSource = p[Keys.TTS_SOURCE] ?: "ai"
            )
        }
        .flowOn(Dispatchers.IO)

    suspend fun saveProvider(providerName: String, baseUrl: String, model: String, apiKey: String) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanKey = apiKey.trim()
        val encrypted = SecretBox.encrypt(cleanKey)
        context.dataStore.edit { p ->
            p[Keys.PROVIDER_NAME] = providerName.trim().ifBlank { "Custom" }
            p[Keys.BASE_URL] = cleanBase
            p[Keys.MODEL] = model.trim()
            p[Keys.API_KEY_ENC] = encrypted
        }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setTheme(mode: String) {
        context.dataStore.edit { it[Keys.THEME] = mode }
    }

    suspend fun setImageSource(source: String) {
        context.dataStore.edit { it[Keys.IMAGE_SOURCE] = source }
    }

    suspend fun setTtsSource(source: String) {
        context.dataStore.edit { it[Keys.TTS_SOURCE] = source }
    }
}
