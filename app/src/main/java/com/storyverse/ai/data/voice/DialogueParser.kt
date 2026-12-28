package com.storyverse.ai.data.voice

import com.storyverse.ai.data.db.StoryCharacter

data class DialogueSegment(val speaker: StoryCharacter?, val text: String)

/**
 * Splits scene dialogue into segments. Lines written as "Name: line" whose
 * name matches one of the project's characters become character segments
 * (so each character can use its own TTS voice); everything else is narration.
 * If no line matches a character the whole dialogue stays a single segment.
 */
object DialogueParser {

    fun segments(dialogue: String, characters: List<StoryCharacter>): List<DialogueSegment> {
        val lines = dialogue.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val result = ArrayList<DialogueSegment>()
        var matchedAny = false
        for (line in lines) {
            val match = matchSpeaker(line, characters)
            if (match != null) {
                result.add(DialogueSegment(match.first, match.second))
                matchedAny = true
            } else {
                result.add(DialogueSegment(null, line))
            }
        }
        if (!matchedAny) return listOf(DialogueSegment(null, lines.joinToString(" ")))
        return result
    }

    private fun matchSpeaker(line: String, characters: List<StoryCharacter>): Pair<StoryCharacter, String>? {
        var colon = -1
        for (i in line.indices) {
            val ch = line[i]
            if (ch == ':' || ch == '\uFF1A') {
                colon = i
                break
            }
        }
        if (colon <= 0 || colon > 40) return null
        val rawName = normalize(line.substring(0, colon))
        if (rawName.isEmpty()) return null
        val character = characters.firstOrNull { normalize(it.name) == rawName } ?: return null
        val rest = line.substring(colon + 1).trim()
        if (rest.isEmpty()) return null
        return Pair(character, rest)
    }

    private fun normalize(name: String): String =
        name.trim().lowercase().trim('"', '\'', '\u00AB', '\u00BB', '\u201C', '\u201D', ' ', '\u00A0')
}
