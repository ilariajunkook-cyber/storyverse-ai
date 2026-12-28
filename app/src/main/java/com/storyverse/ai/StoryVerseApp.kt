package com.storyverse.ai

import android.app.Application
import com.storyverse.ai.data.StoryRepository
import com.storyverse.ai.data.ai.AiClient
import com.storyverse.ai.data.ai.ImageGenerator
import com.storyverse.ai.data.db.AppDatabase
import com.storyverse.ai.data.prefs.SettingsStore
import com.storyverse.ai.data.voice.TtsClient

class StoryVerseApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val aiClient: AiClient by lazy { AiClient() }
    val imageGenerator: ImageGenerator by lazy { ImageGenerator() }
    val ttsClient: TtsClient by lazy { TtsClient() }
    val repository: StoryRepository by lazy { StoryRepository(database) }
}
