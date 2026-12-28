package com.storyverse.ai.data

import com.storyverse.ai.data.ai.SceneDraft
import com.storyverse.ai.data.db.AppDatabase
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.data.db.ProviderProfile
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.db.StoryCharacter
import com.storyverse.ai.data.db.StoryNote
import com.storyverse.ai.data.prefs.SecretBox
import kotlinx.coroutines.flow.Flow

class StoryRepository(private val db: AppDatabase) {
    private val projects = db.projectDao()
    private val characters = db.characterDao()
    private val notes = db.noteDao()
    private val scenes = db.sceneDao()
    private val providers = db.providerDao()

    fun observeProjects(): Flow<List<Project>> = projects.observeAll()
    fun observeProject(id: Long): Flow<Project?> = projects.observeById(id)
    fun observeCharacters(projectId: Long): Flow<List<StoryCharacter>> = characters.observeForProject(projectId)
    fun observeNotes(projectId: Long): Flow<List<StoryNote>> = notes.observeForProject(projectId)
    fun observeScenes(projectId: Long): Flow<List<Scene>> = scenes.observeForProject(projectId)
    fun observeProviders(): Flow<List<ProviderProfile>> = providers.observeAll()

    suspend fun getProject(id: Long): Project? = projects.getById(id)
    suspend fun listProjects(): List<Project> = projects.listAll()
    suspend fun listCharacters(projectId: Long): List<StoryCharacter> = characters.listForProject(projectId)
    suspend fun listNotes(projectId: Long): List<StoryNote> = notes.listForProject(projectId)
    suspend fun listScenes(projectId: Long): List<Scene> = scenes.listForProject(projectId)
    suspend fun getScene(id: Long): Scene? = scenes.getById(id)

    suspend fun createProject(
        title: String,
        type: String,
        premise: String,
        language: String,
        style: String
    ): Long {
        val now = System.currentTimeMillis()
        return projects.insert(
            Project(
                title = title.trim(),
                type = type,
                premise = premise.trim(),
                language = language,
                style = style.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteProject(project: Project) = projects.delete(project)

    suspend fun saveScript(projectId: Long, script: String) {
        projects.updateScript(projectId, script, System.currentTimeMillis())
    }

    suspend fun addCharacter(
        projectId: Long,
        name: String,
        description: String,
        appearance: String,
        notes: String,
        voice: String = ""
    ) {
        characters.insert(
            StoryCharacter(
                projectId = projectId,
                name = name.trim(),
                description = description.trim(),
                appearance = appearance.trim(),
                notes = notes.trim(),
                voice = voice.trim()
            )
        )
    }

    suspend fun updateCharacter(item: StoryCharacter) = characters.update(item)
    suspend fun deleteCharacter(item: StoryCharacter) = characters.delete(item)

    suspend fun addNote(projectId: Long, kind: String, content: String) {
        notes.insert(StoryNote(projectId = projectId, kind = kind, content = content.trim()))
    }

    suspend fun deleteNote(item: StoryNote) = notes.delete(item)

    suspend fun addScene(
        projectId: Long,
        title: String,
        description: String,
        status: String,
        visualPrompt: String = "",
        dialogue: String = ""
    ) {
        val nextOrder = scenes.maxOrder(projectId) + 1
        scenes.insert(
            Scene(
                projectId = projectId,
                orderIndex = nextOrder,
                title = title.trim(),
                description = description.trim(),
                status = status,
                visualPrompt = visualPrompt.trim(),
                dialogue = dialogue.trim()
            )
        )
    }

    suspend fun addGeneratedScenes(projectId: Long, drafts: List<SceneDraft>) {
        var order = scenes.maxOrder(projectId)
        drafts.forEach { d ->
            order += 1
            scenes.insert(
                Scene(
                    projectId = projectId,
                    orderIndex = order,
                    title = d.title.trim().ifBlank { "Scene $order" },
                    description = d.description.trim(),
                    visualPrompt = d.visualPrompt.trim(),
                    dialogue = d.dialogue.trim()
                )
            )
        }
    }

    suspend fun updateScene(item: Scene) = scenes.update(item)
    suspend fun deleteScene(item: Scene) = scenes.delete(item)

    suspend fun clearMediaPath(path: String) {
        scenes.clearImagePath(path)
        scenes.clearAudioPath(path)
    }

    suspend fun providerCount(): Int = providers.count()
    suspend fun listProviders(kind: String): List<ProviderProfile> = providers.listByKind(kind)
    suspend fun getProvider(id: Long): ProviderProfile? = providers.getById(id)
    suspend fun getActiveProvider(kind: String): ProviderProfile? = providers.getActive(kind)

    suspend fun saveProvider(
        id: Long,
        name: String,
        baseUrl: String,
        model: String,
        apiKey: String,
        voice: String,
        kind: String
    ) {
        val cleanKind = when (kind) {
            "image" -> "image"
            "voice" -> "voice"
            else -> "text"
        }
        val defaultName = when (cleanKind) {
            "image" -> "Image provider"
            "voice" -> "Voice provider"
            else -> "Text provider"
        }
        val cleanName = name.trim().ifBlank { defaultName }
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanModel = model.trim()
        val cleanVoice = if (cleanKind == "voice") voice.trim() else ""
        val enc = SecretBox.encrypt(apiKey.trim())
        if (id == 0L) {
            val shouldBeActive = providers.getActive(cleanKind) == null
            providers.insert(
                ProviderProfile(
                    name = cleanName,
                    baseUrl = cleanBase,
                    model = cleanModel,
                    voice = cleanVoice,
                    apiKeyEnc = enc,
                    kind = cleanKind,
                    isActive = shouldBeActive
                )
            )
        } else {
            val existing = providers.getById(id) ?: return
            providers.update(
                existing.copy(
                    name = cleanName,
                    baseUrl = cleanBase,
                    model = cleanModel,
                    voice = cleanVoice,
                    apiKeyEnc = enc,
                    kind = cleanKind
                )
            )
        }
    }

    suspend fun setActiveProvider(id: Long) {
        val profile = providers.getById(id) ?: return
        providers.clearActive(profile.kind)
        providers.markActive(profile.id)
    }

    suspend fun deleteProvider(item: ProviderProfile) = providers.delete(item)
}
