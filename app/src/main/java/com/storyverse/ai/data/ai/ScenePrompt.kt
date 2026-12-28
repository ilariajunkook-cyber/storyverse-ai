package com.storyverse.ai.data.ai

import com.storyverse.ai.data.db.Project
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class SceneParseException(message: String) : Exception(message)

@Serializable
data class SceneDraft(
    val title: String = "",
    val description: String = "",
    @SerialName("visual_prompt") val visualPrompt: String = "",
    val dialogue: String = ""
)

object ScenePrompt {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun languageName(code: String): String = when (code) {
        "en" -> "English"
        "ar-EG" -> "Egyptian Arabic"
        "ar" -> "Modern Standard Arabic"
        else -> code
    }

    fun buildMessages(project: Project): List<ApiMessage> {
        val lang = languageName(project.language)
        val system = """
            You are a storyboard assistant for StoryVerse AI.
            Break the given script into a sequence of short, shootable scenes.
            Return ONLY a valid JSON array (no markdown, no commentary).
            Each element must be an object with exactly these keys:
            "title": short scene title in $lang,
            "description": what happens in the scene, in $lang,
            "visual_prompt": a detailed English prompt for an image generator describing characters, setting, lighting, mood and camera; no text or captions in the image,
            "dialogue": spoken lines in the scene in $lang, or an empty string if none.
            Keep scenes in story order.
        """.trimIndent()

        val user = buildString {
            appendLine("Project: ${project.title}")
            appendLine("Type: ${project.type}")
            if (project.style.isNotBlank()) appendLine("Visual style: ${project.style}")
            appendLine("Script:")
            appendLine(project.script.take(12000))
        }

        return listOf(
            ApiMessage(role = "system", content = system),
            ApiMessage(role = "user", content = user)
        )
    }

    fun parseSceneDrafts(raw: String): List<SceneDraft> {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isEmpty()) throw SceneParseException("empty response")

        val candidates = mutableListOf<String>()
        candidates.add(cleaned)
        val first = cleaned.indexOf('[')
        val last = cleaned.lastIndexOf(']')
        if (first >= 0 && last > first) candidates.add(cleaned.substring(first, last + 1))

        var parsed: List<SceneDraft>? = null
        for (candidate in candidates) {
            val attempt = runCatching { json.decodeFromString<List<SceneDraft>>(candidate) }.getOrNull()
            if (!attempt.isNullOrEmpty()) {
                parsed = attempt
                break
            }
        }
        if (parsed == null) {
            parsed = runCatching {
                val root = json.parseToJsonElement(cleaned).jsonObject
                val array = root["scenes"]?.jsonArray ?: root["data"]?.jsonArray
                array?.map { json.decodeFromJsonElement(SceneDraft.serializer(), it) }
            }.getOrNull()
        }

        val result = parsed?.filter {
            it.title.isNotBlank() || it.description.isNotBlank() || it.visualPrompt.isNotBlank() || it.dialogue.isNotBlank()
        } ?: emptyList()
        if (result.isEmpty()) throw SceneParseException("the response was not a JSON list of scenes")
        return result
    }
}
