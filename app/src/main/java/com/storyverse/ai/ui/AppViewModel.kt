package com.storyverse.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.storyverse.ai.StoryVerseApp
import com.storyverse.ai.data.ai.AiException
import com.storyverse.ai.data.ai.ApiMessage
import com.storyverse.ai.data.ai.ScriptPrompt
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.db.StoryCharacter
import com.storyverse.ai.data.db.StoryNote
import com.storyverse.ai.data.prefs.AppSettings
import com.storyverse.ai.ui.strings.stringsFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScriptGenState(
    val generating: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

data class TestResult(val ok: Boolean, val message: String)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app as StoryVerseApp
    private val repo = container.repository
    private val store = container.settingsStore
    private val ai = container.aiClient

    val settings: StateFlow<AppSettings> = store.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val projects: StateFlow<List<Project>> = repo.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _scriptStates = MutableStateFlow<Map<Long, ScriptGenState>>(emptyMap())
    val scriptStates: StateFlow<Map<Long, ScriptGenState>> = _scriptStates.asStateFlow()

    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing.asStateFlow()

    private val _testResult = MutableStateFlow<TestResult?>(null)
    val testResult: StateFlow<TestResult?> = _testResult.asStateFlow()

    private val _providerSaved = MutableStateFlow(false)
    val providerSaved: StateFlow<Boolean> = _providerSaved.asStateFlow()

    fun observeProject(id: Long): Flow<Project?> = repo.observeProject(id)
    fun observeCharacters(projectId: Long): Flow<List<StoryCharacter>> = repo.observeCharacters(projectId)
    fun observeNotes(projectId: Long): Flow<List<StoryNote>> = repo.observeNotes(projectId)
    fun observeScenes(projectId: Long): Flow<List<Scene>> = repo.observeScenes(projectId)

    fun createProject(title: String, type: String, premise: String, language: String, style: String) {
        viewModelScope.launch { repo.createProject(title, type, premise, language, style) }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch { repo.deleteProject(project) }
    }

    fun addCharacter(projectId: Long, name: String, description: String, appearance: String, notes: String) {
        viewModelScope.launch { repo.addCharacter(projectId, name, description, appearance, notes) }
    }

    fun updateCharacter(item: StoryCharacter) {
        viewModelScope.launch { repo.updateCharacter(item) }
    }

    fun deleteCharacter(item: StoryCharacter) {
        viewModelScope.launch { repo.deleteCharacter(item) }
    }

    fun addNote(projectId: Long, kind: String, content: String) {
        viewModelScope.launch { repo.addNote(projectId, kind, content) }
    }

    fun deleteNote(item: StoryNote) {
        viewModelScope.launch { repo.deleteNote(item) }
    }

    fun addScene(projectId: Long, title: String, description: String, status: String) {
        viewModelScope.launch { repo.addScene(projectId, title, description, status) }
    }

    fun updateScene(item: Scene) {
        viewModelScope.launch { repo.updateScene(item) }
    }

    fun deleteScene(item: Scene) {
        viewModelScope.launch { repo.deleteScene(item) }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch { store.setLanguage(lang) }
    }

    fun setTheme(mode: String) {
        viewModelScope.launch { store.setTheme(mode) }
    }

    fun saveProvider(providerName: String, baseUrl: String, model: String, apiKey: String) {
        viewModelScope.launch {
            store.saveProvider(providerName, baseUrl, model, apiKey)
            _providerSaved.value = true
        }
    }

    fun clearProviderSaved() {
        _providerSaved.value = false
    }

    fun testConnection(providerName: String, baseUrl: String, model: String, apiKey: String) {
        if (_testing.value) return
        val current = settings.value
        val ui = stringsFor(current.language)
        val candidate = AppSettings(
            providerName = providerName.trim(),
            baseUrl = baseUrl.trim().trimEnd('/'),
            model = model.trim(),
            apiKey = apiKey.trim(),
            language = current.language,
            themeMode = current.themeMode
        )
        if (!candidate.isProviderReady) {
            _testResult.value = TestResult(false, ui.errNoProvider)
            return
        }
        _testing.value = true
        _testResult.value = null
        viewModelScope.launch {
            try {
                store.saveProvider(providerName, baseUrl, model, apiKey)
                _providerSaved.value = true
                val reply = ai.chat(
                    settings = candidate,
                    messages = listOf(ApiMessage("user", "Reply with the single word: OK")),
                    maxTokens = 16,
                    temperature = 0.2
                )
                _testResult.value = TestResult(true, ui.testOk + " (" + reply.take(40) + ")")
            } catch (e: Exception) {
                _testResult.value = TestResult(false, ui.testFail + " " + (e.message ?: e.javaClass.simpleName))
            } finally {
                _testing.value = false
            }
        }
    }

    fun generateScript(project: Project) {
        if (_scriptStates.value[project.id]?.generating == true) return
        val current = settings.value
        val ui = stringsFor(current.language)
        if (!current.isProviderReady) {
            _scriptStates.update { it + (project.id to ScriptGenState(error = ui.errNoProvider)) }
            return
        }
        _scriptStates.update { it + (project.id to ScriptGenState(generating = true)) }
        viewModelScope.launch {
            try {
                val fresh = repo.getProject(project.id) ?: project
                val chars = repo.listCharacters(project.id)
                val notes = repo.listNotes(project.id)
                val characterLines = chars.map { c ->
                    listOf(c.name, c.description, c.appearance, c.notes)
                        .filter { it.isNotBlank() }
                        .joinToString(" — ")
                }
                val memoryLines = notes.map { n -> ui.noteKindLabel(n.kind) + ": " + n.content }
                val messages = ScriptPrompt.buildMessages(fresh, characterLines, memoryLines)
                val result = ai.chat(current, messages, maxTokens = 3000, temperature = 0.8)
                repo.saveScript(project.id, result)
                _scriptStates.update { it + (project.id to ScriptGenState(message = ui.scriptDone)) }
            } catch (e: AiException) {
                _scriptStates.update {
                    it + (project.id to ScriptGenState(error = ui.errAi + " " + (e.message ?: "")))
                }
            } catch (e: Exception) {
                _scriptStates.update {
                    it + (project.id to ScriptGenState(error = ui.errAi + " " + (e.message ?: e.javaClass.simpleName)))
                }
            }
        }
    }
}
