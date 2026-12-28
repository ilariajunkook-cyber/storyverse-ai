package com.storyverse.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.storyverse.ai.StoryVerseApp
import com.storyverse.ai.data.MediaEntry
import com.storyverse.ai.data.ai.AiException
import com.storyverse.ai.data.ai.ApiMessage
import com.storyverse.ai.data.ai.ImageException
import com.storyverse.ai.data.ai.SceneParseException
import com.storyverse.ai.data.ai.ScenePrompt
import com.storyverse.ai.data.ai.ScriptPrompt
import com.storyverse.ai.data.ai.isLocalEndpoint
import com.storyverse.ai.data.ai.isProviderReady
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.data.db.ProviderProfile
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.db.StoryCharacter
import com.storyverse.ai.data.db.StoryNote
import com.storyverse.ai.data.prefs.AppSettings
import com.storyverse.ai.data.prefs.DEFAULT_PROVIDER_NAME
import com.storyverse.ai.data.prefs.SecretBox
import com.storyverse.ai.data.video.VideoComposer
import com.storyverse.ai.data.video.VideoException
import com.storyverse.ai.data.voice.DialogueParser
import com.storyverse.ai.data.voice.TtsException
import com.storyverse.ai.data.voice.VoiceException
import com.storyverse.ai.data.voice.VoiceStudio
import com.storyverse.ai.data.voice.WavUtils
import com.storyverse.ai.ui.strings.UiStrings
import com.storyverse.ai.ui.strings.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ScriptGenState(
    val generating: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

data class TestResult(val ok: Boolean, val message: String)

data class GenState(
    val generating: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

data class VoiceTestState(
    val testing: Boolean = false,
    val ok: Boolean? = null,
    val message: String? = null,
    val filePath: String? = null
)

data class VideoExportState(
    val exporting: Boolean = false,
    val progress: Float = 0f,
    val message: String? = null,
    val error: String? = null,
    val videoPath: String? = null,
    val srtPath: String? = null
)

data class DirectorStep(
    val label: String,
    val status: String = "pending",
    val detail: String = ""
)

data class AutoDirectorState(
    val running: Boolean = false,
    val steps: List<DirectorStep> = emptyList(),
    val error: String? = null,
    val finished: Boolean = false
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app as StoryVerseApp
    private val repo = container.repository
    private val store = container.settingsStore
    private val ai = container.aiClient
    private val imageGen = container.imageGenerator
    private val tts = container.ttsClient
    private val appContext: Application = app

    val settings: StateFlow<AppSettings> = store.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val projects: StateFlow<List<Project>> = repo.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val providers: StateFlow<List<ProviderProfile>> = repo.observeProviders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _scriptStates = MutableStateFlow<Map<Long, ScriptGenState>>(emptyMap())
    val scriptStates: StateFlow<Map<Long, ScriptGenState>> = _scriptStates.asStateFlow()

    private val _sceneGenStates = MutableStateFlow<Map<Long, GenState>>(emptyMap())
    val sceneGenStates: StateFlow<Map<Long, GenState>> = _sceneGenStates.asStateFlow()

    private val _sceneImageStates = MutableStateFlow<Map<Long, GenState>>(emptyMap())
    val sceneImageStates: StateFlow<Map<Long, GenState>> = _sceneImageStates.asStateFlow()

    private val _sceneAudioStates = MutableStateFlow<Map<Long, GenState>>(emptyMap())
    val sceneAudioStates: StateFlow<Map<Long, GenState>> = _sceneAudioStates.asStateFlow()

    private val _bulkAudioStates = MutableStateFlow<Map<Long, GenState>>(emptyMap())
    val bulkAudioStates: StateFlow<Map<Long, GenState>> = _bulkAudioStates.asStateFlow()

    private val _voiceState = MutableStateFlow(GenState())
    val voiceState: StateFlow<GenState> = _voiceState.asStateFlow()

    private val _voiceTestState = MutableStateFlow(VoiceTestState())
    val voiceTestState: StateFlow<VoiceTestState> = _voiceTestState.asStateFlow()

    private val _videoStates = MutableStateFlow<Map<Long, VideoExportState>>(emptyMap())
    val videoStates: StateFlow<Map<Long, VideoExportState>> = _videoStates.asStateFlow()

    private val _directorStates = MutableStateFlow<Map<Long, AutoDirectorState>>(emptyMap())
    val directorStates: StateFlow<Map<Long, AutoDirectorState>> = _directorStates.asStateFlow()

    private val _mediaItems = MutableStateFlow<List<MediaEntry>>(emptyList())
    val mediaItems: StateFlow<List<MediaEntry>> = _mediaItems.asStateFlow()

    private val _testing = MutableStateFlow(false)
    val testing: StateFlow<Boolean> = _testing.asStateFlow()

    private val _testResult = MutableStateFlow<TestResult?>(null)
    val testResult: StateFlow<TestResult?> = _testResult.asStateFlow()

    private val _providerSaved = MutableStateFlow(false)
    val providerSaved: StateFlow<Boolean> = _providerSaved.asStateFlow()

    init {
        viewModelScope.launch {
            if (repo.providerCount() == 0) {
                val legacy = store.settings.first()
                repo.saveProvider(
                    id = 0L,
                    name = legacy.providerName.ifBlank { DEFAULT_PROVIDER_NAME },
                    baseUrl = legacy.baseUrl,
                    model = legacy.model,
                    apiKey = legacy.apiKey,
                    voice = "",
                    kind = "text"
                )
            }
        }
    }

    fun observeProject(id: Long): Flow<Project?> = repo.observeProject(id)
    fun observeCharacters(projectId: Long): Flow<List<StoryCharacter>> = repo.observeCharacters(projectId)
    fun observeNotes(projectId: Long): Flow<List<StoryNote>> = repo.observeNotes(projectId)
    fun observeScenes(projectId: Long): Flow<List<Scene>> = repo.observeScenes(projectId)

    fun createProject(title: String, type: String, premise: String, language: String, style: String) {
        viewModelScope.launch { repo.createProject(title, type, premise, language, style) }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            repo.deleteProject(project)
            withContext(Dispatchers.IO) {
                File(appContext.filesDir, "images/${project.id}").deleteRecursively()
                File(appContext.filesDir, "audio/${project.id}").deleteRecursively()
                File(appContext.filesDir, "videos/${project.id}").deleteRecursively()
            }
            refreshMedia()
        }
    }

    fun addCharacter(
        projectId: Long,
        name: String,
        description: String,
        appearance: String,
        notes: String,
        voice: String = ""
    ) {
        viewModelScope.launch { repo.addCharacter(projectId, name, description, appearance, notes, voice) }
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

    fun addScene(projectId: Long, title: String, description: String, status: String, visualPrompt: String = "", dialogue: String = "") {
        viewModelScope.launch { repo.addScene(projectId, title, description, status, visualPrompt, dialogue) }
    }

    fun updateScene(item: Scene) {
        viewModelScope.launch { repo.updateScene(item) }
    }

    fun deleteScene(item: Scene) {
        viewModelScope.launch {
            repo.deleteScene(item)
            withContext(Dispatchers.IO) {
                if (item.imagePath.isNotBlank()) File(item.imagePath).delete()
                if (item.audioPath.isNotBlank()) File(item.audioPath).delete()
            }
            refreshMedia()
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch { store.setLanguage(lang) }
    }

    fun setTheme(mode: String) {
        viewModelScope.launch { store.setTheme(mode) }
    }

    fun setImageSource(source: String) {
        viewModelScope.launch { store.setImageSource(source) }
    }

    fun setTtsSource(source: String) {
        viewModelScope.launch { store.setTtsSource(source) }
    }

    fun saveProviderProfile(
        id: Long,
        name: String,
        baseUrl: String,
        model: String,
        apiKey: String,
        voice: String,
        kind: String
    ) {
        viewModelScope.launch {
            repo.saveProvider(id, name, baseUrl, model, apiKey, voice, kind)
            _providerSaved.value = true
        }
    }

    fun clearProviderSaved() {
        _providerSaved.value = false
    }

    fun setActiveProvider(id: Long) {
        viewModelScope.launch { repo.setActiveProvider(id) }
    }

    fun deleteProvider(profile: ProviderProfile) {
        viewModelScope.launch { repo.deleteProvider(profile) }
    }

    fun testActiveTextProvider() {
        if (_testing.value) return
        val ui = stringsFor(settings.value.language)
        _testing.value = true
        _testResult.value = null
        viewModelScope.launch {
            try {
                val provider = repo.getActiveProvider("text")
                if (provider == null || !isProviderReady(provider)) {
                    _testResult.value = TestResult(false, ui.errNoProvider)
                    return@launch
                }
                val reply = ai.chat(
                    provider = provider,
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

    fun testVoiceProvider(sample: String) {
        if (_voiceTestState.value.testing) return
        val ui = stringsFor(settings.value.language)
        val text = sample.trim().ifEmpty { ui.voiceSampleText }
        _voiceTestState.value = VoiceTestState(testing = true)
        viewModelScope.launch {
            try {
                val provider = repo.getActiveProvider("voice")
                if (provider == null || !isProviderReady(provider)) {
                    _voiceTestState.value = VoiceTestState(ok = false, message = ui.errNoVoiceProvider)
                    return@launch
                }
                val outFile = File(appContext.filesDir, "audio/studio/voice_test_${System.currentTimeMillis()}.wav")
                tts.synthesize(provider, text, outFile, null)
                _voiceTestState.value = VoiceTestState(ok = true, message = ui.voiceTestOk, filePath = outFile.absolutePath)
                refreshMedia()
            } catch (e: Exception) {
                _voiceTestState.value = VoiceTestState(ok = false, message = voiceErrorMessage(e, ui))
            }
        }
    }

    fun generateScript(project: Project) {
        if (_scriptStates.value[project.id]?.generating == true) return
        val ui = stringsFor(settings.value.language)
        _scriptStates.update { it + (project.id to ScriptGenState(generating = true)) }
        viewModelScope.launch {
            try {
                runScriptGeneration(project.id, ui)
                _scriptStates.update { it + (project.id to ScriptGenState(message = ui.scriptDone)) }
            } catch (e: Exception) {
                _scriptStates.update {
                    it + (project.id to ScriptGenState(error = ui.errAi + " " + (e.message ?: e.javaClass.simpleName)))
                }
            }
        }
    }

    private suspend fun runScriptGeneration(projectId: Long, ui: UiStrings): String {
        val provider = repo.getActiveProvider("text")
        if (provider == null || !isProviderReady(provider)) throw AiException(ui.errNoProvider)
        val fresh = repo.getProject(projectId) ?: throw AiException("project not found")
        val chars = repo.listCharacters(projectId)
        val notes = repo.listNotes(projectId)
        val characterLines = chars.map { c ->
            listOf(c.name, c.description, c.appearance, c.notes)
                .filter { it.isNotBlank() }
                .joinToString(" — ")
        }
        val memoryLines = notes.map { n -> ui.noteKindLabel(n.kind) + ": " + n.content }
        val messages = ScriptPrompt.buildMessages(fresh, characterLines, memoryLines)
        val result = ai.chat(provider, messages, maxTokens = 3000, temperature = 0.8)
        repo.saveScript(projectId, result)
        return result
    }

    fun generateScenes(project: Project) {
        if (_sceneGenStates.value[project.id]?.generating == true) return
        val ui = stringsFor(settings.value.language)
        if (project.script.isBlank()) {
            _sceneGenStates.update { it + (project.id to GenState(error = ui.errNoScript)) }
            return
        }
        _sceneGenStates.update { it + (project.id to GenState(generating = true)) }
        viewModelScope.launch {
            try {
                runSceneGeneration(project.id, ui)
                _sceneGenStates.update { it + (project.id to GenState(message = ui.scenesDone)) }
            } catch (e: SceneParseException) {
                _sceneGenStates.update {
                    it + (project.id to GenState(error = ui.errScenesParse + " " + (e.message ?: "")))
                }
            } catch (e: Exception) {
                _sceneGenStates.update {
                    it + (project.id to GenState(error = ui.errAi + " " + (e.message ?: e.javaClass.simpleName)))
                }
            }
        }
    }

    private suspend fun runSceneGeneration(projectId: Long, ui: UiStrings) {
        val provider = repo.getActiveProvider("text")
        if (provider == null || !isProviderReady(provider)) throw AiException(ui.errNoProvider)
        val fresh = repo.getProject(projectId) ?: throw AiException("project not found")
        if (fresh.script.isBlank()) throw AiException(ui.errNoScript)
        val raw = ai.chat(provider, ScenePrompt.buildMessages(fresh), maxTokens = 3500, temperature = 0.4)
        val drafts = ScenePrompt.parseSceneDrafts(raw)
        repo.addGeneratedScenes(projectId, drafts)
    }

    private fun scenePromptFor(project: Project, scene: Scene): String {
        val base = scene.visualPrompt.ifBlank { scene.description }.ifBlank { scene.title }
        val style = project.style.trim()
        return if (style.isNotBlank()) "$base, $style" else base
    }

    fun generateImageForScene(project: Project, scene: Scene) {
        if (_sceneImageStates.value[scene.id]?.generating == true) return
        val ui = stringsFor(settings.value.language)
        _sceneImageStates.update { it + (scene.id to GenState(generating = true)) }
        viewModelScope.launch {
            try {
                runImageGeneration(project, scene, ui)
                _sceneImageStates.update { it + (scene.id to GenState(message = ui.imageDone)) }
                refreshMedia()
            } catch (e: Exception) {
                _sceneImageStates.update {
                    it + (scene.id to GenState(error = ui.errImage + " " + (e.message ?: e.javaClass.simpleName)))
                }
            }
        }
    }

    private suspend fun runImageGeneration(project: Project, scene: Scene, ui: UiStrings) {
        val outFile = File(appContext.filesDir, "images/${project.id}/scene_${scene.orderIndex}.png")
        val prompt = scenePromptFor(project, scene)
        if (prompt.isBlank()) throw ImageException("empty prompt")
        if (settings.value.imageSource == "provider") {
            val provider = repo.getActiveProvider("image")
            if (provider == null || provider.baseUrl.isBlank() || provider.model.isBlank()) {
                throw ImageException(ui.errNoActiveImage)
            }
            val key = SecretBox.decrypt(provider.apiKeyEnc).trim()
            if (key.isBlank() && !isLocalEndpoint(provider.baseUrl)) {
                throw ImageException(ui.errNoActiveImage)
            }
            imageGen.generateWithProvider(provider, prompt, outFile)
        } else {
            imageGen.generatePollinations(prompt, outFile)
        }
        val latest = repo.getScene(scene.id) ?: scene
        repo.updateScene(latest.copy(imagePath = outFile.absolutePath))
    }

    private data class SpeechOutcome(val usedDevice: Boolean)

    private suspend fun synthesizeSpeech(
        project: Project,
        text: String,
        outFile: File,
        characters: List<StoryCharacter> = emptyList(),
        voiceOverride: String? = null,
        allowCharacterVoices: Boolean = false
    ): SpeechOutcome {
        val clean = text.trim()
        if (clean.isEmpty()) throw VoiceException("empty_text")
        if (settings.value.ttsSource == "device") {
            val lang = if (project.language.startsWith("en")) "en" else "ar"
            VoiceStudio.synthesize(appContext, clean, lang, outFile)
            return SpeechOutcome(true)
        }
        val provider = repo.getActiveProvider("voice")
        if (provider == null || !isProviderReady(provider)) throw TtsException("no_voice_provider")
        if (allowCharacterVoices && characters.isNotEmpty()) {
            val segments = DialogueParser.segments(clean, characters)
            val hasCharacter = segments.any { it.speaker != null }
            if (hasCharacter) {
                outFile.parentFile?.mkdirs()
                val tmpDir = File(outFile.parentFile, "scene_tmp_${System.nanoTime()}")
                tmpDir.mkdirs()
                try {
                    val parts = ArrayList<File>()
                    segments.forEachIndexed { idx, seg ->
                        val charVoice = seg.speaker?.voice?.trim()
                        val voice = if (charVoice.isNullOrEmpty()) voiceOverride else charVoice
                        val part = File(tmpDir, "seg_$idx.wav")
                        tts.synthesize(provider, seg.text, part, voice)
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
                } finally {
                    tmpDir.deleteRecursively()
                }
                return SpeechOutcome(false)
            }
        }
        tts.synthesize(provider, clean, outFile, voiceOverride)
        return SpeechOutcome(false)
    }

    fun generateAudioForScene(project: Project, scene: Scene) {
        if (_sceneAudioStates.value[scene.id]?.generating == true) return
        val ui = stringsFor(settings.value.language)
        val text = scene.dialogue.trim()
        if (text.isEmpty()) {
            _sceneAudioStates.update { it + (scene.id to GenState(error = ui.errNoDialogue)) }
            return
        }
        _sceneAudioStates.update { it + (scene.id to GenState(generating = true)) }
        viewModelScope.launch {
            try {
                val outFile = File(appContext.filesDir, "audio/${project.id}/scene_${scene.orderIndex}.wav")
                val chars = repo.listCharacters(project.id)
                val outcome = synthesizeSpeech(
                    project = project,
                    text = text,
                    outFile = outFile,
                    characters = chars,
                    voiceOverride = null,
                    allowCharacterVoices = true
                )
                val latest = repo.getScene(scene.id) ?: scene
                repo.updateScene(latest.copy(audioPath = outFile.absolutePath))
                _sceneAudioStates.update {
                    it + (scene.id to GenState(message = if (outcome.usedDevice) ui.voiceDoneDevice else ui.voiceDoneAi))
                }
                refreshMedia()
            } catch (e: Exception) {
                _sceneAudioStates.update { it + (scene.id to GenState(error = voiceErrorMessage(e, ui))) }
            }
        }
    }

    fun synthesizeAllDialogue(project: Project) {
        if (_bulkAudioStates.value[project.id]?.generating == true) return
        val ui = stringsFor(settings.value.language)
        _bulkAudioStates.update { it + (project.id to GenState(generating = true)) }
        viewModelScope.launch {
            try {
                val scenes = repo.listScenes(project.id)
                val withDialogue = scenes.filter { it.dialogue.isNotBlank() }
                if (withDialogue.isEmpty()) {
                    _bulkAudioStates.update { it + (project.id to GenState(error = ui.stepNoDialogue)) }
                    return@launch
                }
                val chars = repo.listCharacters(project.id)
                var done = 0
                var deviceUsed = false
                for (scene in withDialogue) {
                    _bulkAudioStates.update {
                        it + (project.id to GenState(generating = true, message = "$done/${withDialogue.size}"))
                    }
                    val outFile = File(appContext.filesDir, "audio/${project.id}/scene_${scene.orderIndex}.wav")
                    val outcome = synthesizeSpeech(
                        project = project,
                        text = scene.dialogue.trim(),
                        outFile = outFile,
                        characters = chars,
                        voiceOverride = null,
                        allowCharacterVoices = true
                    )
                    if (outcome.usedDevice) deviceUsed = true
                    val latest = repo.getScene(scene.id) ?: scene
                    repo.updateScene(latest.copy(audioPath = outFile.absolutePath))
                    done++
                }
                refreshMedia()
                val suffix = if (deviceUsed) ui.voiceDoneDevice else ui.voiceDoneAi
                _bulkAudioStates.update {
                    it + (project.id to GenState(message = ui.allDialogueDone + " ($done) — " + suffix))
                }
            } catch (e: Exception) {
                _bulkAudioStates.update { it + (project.id to GenState(error = voiceErrorMessage(e, ui))) }
            }
        }
    }

    fun generateVoiceText(text: String, language: String) {
        if (_voiceState.value.generating) return
        val ui = stringsFor(settings.value.language)
        if (text.isBlank()) {
            _voiceState.value = GenState(error = ui.errVoiceEmpty)
            return
        }
        _voiceState.value = GenState(generating = true)
        viewModelScope.launch {
            try {
                val outFile = File(appContext.filesDir, "audio/studio/voice_${System.currentTimeMillis()}.wav")
                if (settings.value.ttsSource == "device") {
                    VoiceStudio.synthesize(appContext, text.trim(), language, outFile)
                    _voiceState.value = GenState(message = ui.voiceDoneDevice)
                } else {
                    val provider = repo.getActiveProvider("voice")
                    if (provider == null || !isProviderReady(provider)) throw TtsException("no_voice_provider")
                    tts.synthesize(provider, text.trim(), outFile, null)
                    _voiceState.value = GenState(message = ui.voiceDoneAi)
                }
                refreshMedia()
            } catch (e: Exception) {
                _voiceState.value = GenState(error = voiceErrorMessage(e, ui))
            }
        }
    }

    private fun voiceErrorMessage(e: Exception, ui: UiStrings): String = when {
        e is TtsException -> when (e.message) {
            "no_voice_provider" -> ui.errNoVoiceProvider
            "empty_text" -> ui.errVoiceEmpty
            "voice is empty" -> ui.errVoiceNoVoice
            "API key is missing" -> ui.errVoiceNoKey
            else -> ui.errVoice + " " + (e.message ?: "")
        }
        e is VoiceException -> when (e.message) {
            "tts_init_failed" -> ui.errTtsInit
            "missing_arabic" -> ui.errTtsArabicMissing
            "missing_english" -> ui.errTtsEnglishMissing
            "empty_text" -> ui.errVoiceEmpty
            "empty_audio", "synth_failed", "synth_start_failed" -> ui.errVoice
            else -> ui.errVoice + " " + (e.message ?: "")
        }
        else -> ui.errVoice + " " + (e.message ?: e.javaClass.simpleName)
    }

    private fun isSkippableAudioError(e: Exception): Boolean {
        if (e is VoiceException) {
            return e.message == "missing_arabic" || e.message == "missing_english" ||
                e.message == "tts_init_failed" || e.message == "empty_audio"
        }
        if (e is TtsException) return e.message == "no_voice_provider"
        return false
    }

    fun exportVideo(projectId: Long) {
        val current = _videoStates.value[projectId]
        if (current?.exporting == true) return
        val ui = stringsFor(settings.value.language)
        _videoStates.update { it + (projectId to VideoExportState(exporting = true, progress = 0f)) }
        viewModelScope.launch {
            try {
                val project = repo.getProject(projectId) ?: throw VideoException("project_not_found")
                val scenes = repo.listScenes(projectId)
                if (scenes.isEmpty()) throw VideoException("no_scenes")
                val dir = File(appContext.filesDir, "videos/$projectId")
                val result = withContext(Dispatchers.IO) {
                    VideoComposer.compose(project.title, scenes, dir) { p ->
                        val clamped = p.coerceIn(0f, 1f)
                        _videoStates.update { map ->
                            val state = map[projectId] ?: VideoExportState(exporting = true)
                            map + (projectId to state.copy(progress = clamped))
                        }
                    }
                }
                _videoStates.update {
                    it + (projectId to VideoExportState(
                        exporting = false,
                        progress = 1f,
                        message = ui.videoDone,
                        videoPath = result.videoPath,
                        srtPath = result.srtPath
                    ))
                }
                refreshMedia()
            } catch (e: Exception) {
                val isNoScenes = e is VideoException && e.message == "no_scenes"
                val detail = when {
                    isNoScenes -> ui.videoNoScenes
                    else -> e.message ?: e.javaClass.simpleName
                }
                val text = if (isNoScenes) detail else ui.errVideo + " " + detail
                _videoStates.update {
                    it + (projectId to VideoExportState(exporting = false, error = text))
                }
            }
        }
    }

    fun runAutoDirector(projectId: Long) {
        if (_directorStates.value[projectId]?.running == true) return
        val ui = stringsFor(settings.value.language)
        val initialSteps = listOf(
            DirectorStep(ui.stepScript, "pending"),
            DirectorStep(ui.stepScenes, "pending"),
            DirectorStep(ui.stepImages, "pending"),
            DirectorStep(ui.stepAudio, "pending")
        )
        _directorStates.update { it + (projectId to AutoDirectorState(running = true, steps = initialSteps)) }
        viewModelScope.launch {
            fun setStep(index: Int, status: String, detail: String = "") {
                _directorStates.update { map ->
                    val cur = map[projectId] ?: return@update map
                    val steps = cur.steps.toMutableList()
                    if (index < steps.size) steps[index] = steps[index].copy(status = status, detail = detail)
                    map + (projectId to cur.copy(steps = steps))
                }
            }

            try {
                var project = repo.getProject(projectId) ?: throw AiException("project not found")

                setStep(0, "running")
                if (project.script.isBlank()) {
                    runScriptGeneration(projectId, ui)
                    setStep(0, "done")
                    project = repo.getProject(projectId) ?: project
                } else {
                    setStep(0, "skipped")
                }

                setStep(1, "running")
                var scenes = repo.listScenes(projectId)
                if (scenes.isEmpty()) {
                    val fresh = repo.getProject(projectId) ?: project
                    if (fresh.script.isBlank()) throw AiException(ui.errNoScript)
                    runSceneGeneration(projectId, ui)
                    scenes = repo.listScenes(projectId)
                    setStep(1, "done", scenes.size.toString())
                } else {
                    setStep(1, "skipped", scenes.size.toString())
                }
                if (scenes.isEmpty()) throw AiException(ui.errScenesParse)

                setStep(2, "running", "0/${scenes.size}")
                var doneImages = 0
                for (scene in scenes) {
                    val expected = File(appContext.filesDir, "images/$projectId/scene_${scene.orderIndex}.png")
                    if (scene.imagePath.isNotBlank() && File(scene.imagePath).exists()) {
                        doneImages++
                    } else if (expected.exists()) {
                        repo.updateScene(scene.copy(imagePath = expected.absolutePath))
                        doneImages++
                    } else {
                        runImageGeneration(project, scene, ui)
                        doneImages++
                    }
                    setStep(2, "running", "$doneImages/${scenes.size}")
                }
                setStep(2, "done", "$doneImages/${scenes.size}")

                val withDialogue = scenes.filter { it.dialogue.isNotBlank() }
                if (withDialogue.isEmpty()) {
                    setStep(3, "skipped", ui.stepNoDialogue)
                } else {
                    setStep(3, "running", "0/${withDialogue.size}")
                    var doneAudio = 0
                    var skippedReason: String? = null
                    val chars = repo.listCharacters(projectId)
                    for (scene in withDialogue) {
                        val outFile = File(appContext.filesDir, "audio/$projectId/scene_${scene.orderIndex}.wav")
                        if (scene.audioPath.isNotBlank() && File(scene.audioPath).exists()) {
                            doneAudio++
                        } else {
                            try {
                                synthesizeSpeech(
                                    project = project,
                                    text = scene.dialogue.trim(),
                                    outFile = outFile,
                                    characters = chars,
                                    voiceOverride = null,
                                    allowCharacterVoices = true
                                )
                                val latest = repo.getScene(scene.id) ?: scene
                                repo.updateScene(latest.copy(audioPath = outFile.absolutePath))
                                doneAudio++
                            } catch (e: Exception) {
                                if (isSkippableAudioError(e)) {
                                    skippedReason = voiceErrorMessage(e, ui)
                                    break
                                } else {
                                    throw e
                                }
                            }
                        }
                        setStep(3, "running", "$doneAudio/${withDialogue.size}")
                    }
                    val reason = skippedReason
                    if (reason != null) {
                        setStep(3, "skipped", reason)
                    } else {
                        setStep(3, "done", "$doneAudio/${withDialogue.size}")
                    }
                }

                refreshMedia()
                _directorStates.update { map ->
                    val cur = map[projectId] ?: return@update map
                    map + (projectId to cur.copy(running = false, finished = true))
                }
            } catch (e: Exception) {
                val failure = when (e) {
                    is ImageException -> ui.errImage + " " + (e.message ?: "")
                    is VoiceException, is TtsException -> voiceErrorMessage(e, ui)
                    is SceneParseException -> ui.errScenesParse + " " + (e.message ?: "")
                    else -> ui.errAi + " " + (e.message ?: e.javaClass.simpleName)
                }
                _directorStates.update { map ->
                    val cur = map[projectId] ?: return@update map
                    val steps = cur.steps.map {
                        if (it.status == "running") it.copy(status = "error", detail = failure) else it
                    }
                    map + (projectId to cur.copy(running = false, finished = true, steps = steps, error = failure))
                }
                refreshMedia()
            }
        }
    }

    fun refreshMedia() {
        viewModelScope.launch {
            val ui = stringsFor(settings.value.language)
            val items = withContext(Dispatchers.IO) {
                val projectsById = repo.listProjects().associateBy { it.id }
                val result = mutableListOf<MediaEntry>()
                val imagesRoot = File(appContext.filesDir, "images")
                imagesRoot.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                    val pid = dir.name.toLongOrNull()
                    val title = if (pid != null) (projectsById[pid]?.title ?: dir.name) else dir.name
                    dir.listFiles()?.filter { it.isFile }?.forEach { f ->
                        result.add(MediaEntry(f.absolutePath, f.name, "image", pid, title, f.lastModified()))
                    }
                }
                val audioRoot = File(appContext.filesDir, "audio")
                audioRoot.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                    val pid = dir.name.toLongOrNull()
                    val title = when {
                        pid != null -> projectsById[pid]?.title ?: dir.name
                        dir.name == "studio" -> ui.voiceStudioTitle
                        else -> dir.name
                    }
                    dir.listFiles()?.filter { it.isFile }?.forEach { f ->
                        result.add(MediaEntry(f.absolutePath, f.name, "audio", pid, title, f.lastModified()))
                    }
                }
                val videosRoot = File(appContext.filesDir, "videos")
                videosRoot.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                    val pid = dir.name.toLongOrNull()
                    val title = if (pid != null) (projectsById[pid]?.title ?: dir.name) else dir.name
                    dir.listFiles()?.filter { it.isFile && it.extension.lowercase() == "mp4" }?.forEach { f ->
                        result.add(MediaEntry(f.absolutePath, f.name, "video", pid, title, f.lastModified()))
                    }
                }
                result.sortedByDescending { it.modifiedAt }
            }
            _mediaItems.value = items
        }
    }

    fun deleteMedia(entry: MediaEntry) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val f = File(entry.path)
                if (f.exists()) f.delete()
                val parent = f.parentFile
                if (parent != null && parent.isDirectory && parent.listFiles()?.isEmpty() == true) {
                    parent.delete()
                }
            }
            repo.clearMediaPath(entry.path)
            refreshMedia()
        }
    }
}
