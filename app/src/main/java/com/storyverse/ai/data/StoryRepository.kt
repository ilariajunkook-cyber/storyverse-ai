package com.storyverse.ai.data

import com.storyverse.ai.data.db.AppDatabase
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.db.StoryCharacter
import com.storyverse.ai.data.db.StoryNote
import kotlinx.coroutines.flow.Flow

class StoryRepository(private val db: AppDatabase) {
    private val projects = db.projectDao()
    private val characters = db.characterDao()
    private val notes = db.noteDao()
    private val scenes = db.sceneDao()

    fun observeProjects(): Flow<List<Project>> = projects.observeAll()
    fun observeProject(id: Long): Flow<Project?> = projects.observeById(id)
    fun observeCharacters(projectId: Long): Flow<List<StoryCharacter>> = characters.observeForProject(projectId)
    fun observeNotes(projectId: Long): Flow<List<StoryNote>> = notes.observeForProject(projectId)
    fun observeScenes(projectId: Long): Flow<List<Scene>> = scenes.observeForProject(projectId)

    suspend fun getProject(id: Long): Project? = projects.getById(id)
    suspend fun listCharacters(projectId: Long): List<StoryCharacter> = characters.listForProject(projectId)
    suspend fun listNotes(projectId: Long): List<StoryNote> = notes.listForProject(projectId)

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

    suspend fun addCharacter(projectId: Long, name: String, description: String, appearance: String, notes: String) {
        characters.insert(
            StoryCharacter(
                projectId = projectId,
                name = name.trim(),
                description = description.trim(),
                appearance = appearance.trim(),
                notes = notes.trim()
            )
        )
    }

    suspend fun updateCharacter(item: StoryCharacter) = characters.update(item)
    suspend fun deleteCharacter(item: StoryCharacter) = characters.delete(item)

    suspend fun addNote(projectId: Long, kind: String, content: String) {
        notes.insert(StoryNote(projectId = projectId, kind = kind, content = content.trim()))
    }

    suspend fun deleteNote(item: StoryNote) = notes.delete(item)

    suspend fun addScene(projectId: Long, title: String, description: String, status: String) {
        val nextOrder = scenes.maxOrder(projectId) + 1
        scenes.insert(
            Scene(
                projectId = projectId,
                orderIndex = nextOrder,
                title = title.trim(),
                description = description.trim(),
                status = status
            )
        )
    }

    suspend fun updateScene(item: Scene) = scenes.update(item)
    suspend fun deleteScene(item: Scene) = scenes.delete(item)
}
