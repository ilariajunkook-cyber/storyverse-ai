package com.storyverse.ai.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storyverse.ai.data.db.ProviderProfile
import com.storyverse.ai.data.prefs.SecretBox
import com.storyverse.ai.ui.AppViewModel
import com.storyverse.ai.ui.components.ConfirmDeleteDialog
import com.storyverse.ai.ui.components.ScreenScaffold
import com.storyverse.ai.ui.components.SelectorField
import com.storyverse.ai.ui.strings.LocalStrings
import com.storyverse.ai.ui.strings.UiStrings
import java.io.File

private data class ProviderPreset(
    val name: String,
    val baseUrl: String,
    val model: String,
    val voice: String = "",
    val kind: String = "text"
)

private fun presetsFor(): List<ProviderPreset> {
    return listOf(
        ProviderPreset(
            name = "Google Gemini (free tier)",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            model = "gemini-2.0-flash"
        ),
        ProviderPreset(
            name = "Groq (free tier)",
            baseUrl = "https://api.groq.com/openai/v1",
            model = "llama-3.3-70b-versatile"
        ),
        ProviderPreset(
            name = "OpenRouter (free models)",
            baseUrl = "https://openrouter.ai/api/v1",
            model = "meta-llama/llama-3.3-70b-instruct:free"
        ),
        ProviderPreset(
            name = "Ollama (local, edit IP)",
            baseUrl = "http://192.168.1.100:11434/v1",
            model = "llama3.1"
        )
    )
}

private fun voicePresetsFor(): List<ProviderPreset> {
    return listOf(
        ProviderPreset(
            name = "Groq Orpheus (AR)",
            baseUrl = "https://api.groq.com/openai/v1",
            model = "canopylabs/orpheus-arabic-saudi",
            voice = "noura",
            kind = "voice"
        ),
        ProviderPreset(
            name = "Groq Orpheus (EN)",
            baseUrl = "https://api.groq.com/openai/v1",
            model = "canopylabs/orpheus-v1-english",
            voice = "autumn",
            kind = "voice"
        ),
        ProviderPreset(
            name = "Pollinations TTS",
            baseUrl = "https://gen.pollinations.ai/v1",
            model = "openai/tts-1",
            voice = "alloy",
            kind = "voice"
        ),
        ProviderPreset(
            name = "OpenAI TTS (paid)",
            baseUrl = "https://api.openai.com/v1",
            model = "tts-1",
            voice = "alloy",
            kind = "voice"
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val strings = LocalStrings.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val providers by vm.providers.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    val testResult by vm.testResult.collectAsStateWithLifecycle()
    val voiceTest by vm.voiceTestState.collectAsStateWithLifecycle()

    var addingKind by remember { mutableStateOf<String?>(null) }
    var editingProvider by remember { mutableStateOf<ProviderProfile?>(null) }
    var presetSeed by remember { mutableStateOf<ProviderPreset?>(null) }
    var pendingDelete by remember { mutableStateOf<ProviderProfile?>(null) }
    var voiceSample by remember { mutableStateOf("") }
    var playingTest by remember { mutableStateOf(false) }
    var testPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(Unit) {
        if (voiceSample.isEmpty()) voiceSample = strings.voiceSampleText
    }

    fun stopTest() {
        runCatching { testPlayer?.stop() }
        runCatching { testPlayer?.release() }
        testPlayer = null
        playingTest = false
    }

    fun toggleTestPlay(path: String) {
        if (playingTest) {
            stopTest()
            return
        }
        stopTest()
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            mp.setDataSource(path)
            mp.prepare()
            mp.setOnCompletionListener { stopTest() }
            mp.start()
            testPlayer = mp
            playingTest = true
        } catch (e: Exception) {
            runCatching { mp.release() }
            testPlayer = null
            playingTest = false
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopTest() }
    }

    val textProviders = providers.filter { it.kind == "text" }
    val imageProviders = providers.filter { it.kind == "image" }
    val voiceProviders = providers.filter { it.kind == "voice" }
    val activeImage = imageProviders.firstOrNull { it.isActive }
    val activeVoice = voiceProviders.firstOrNull { it.isActive }

    ScreenScaffold(title = strings.settingsTitle) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.providerSection, style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.providerHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = strings.freeNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(strings.presetsLabel, style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presetsFor().forEach { preset ->
                            AssistChip(
                                onClick = {
                                    presetSeed = preset
                                    editingProvider = null
                                    addingKind = "text"
                                },
                                label = { Text(preset.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                presetSeed = null
                                editingProvider = null
                                addingKind = "text"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.addProvider + " • " + strings.kindText, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                presetSeed = null
                                editingProvider = null
                                addingKind = "image"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.addProvider + " • " + strings.kindImage, maxLines = 1)
                        }
                    }
                }
            }

            Text(strings.textProviders, style = MaterialTheme.typography.titleMedium)
            if (textProviders.isEmpty()) {
                Text(
                    text = strings.noTextProviders,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                textProviders.forEach { profile ->
                    key(profile.id) {
                        ProviderCard(
                            profile = profile,
                            strings = strings,
                            onSetActive = { vm.setActiveProvider(profile.id) },
                            onEdit = {
                                presetSeed = null
                                addingKind = null
                                editingProvider = profile
                            },
                            onDelete = { pendingDelete = profile }
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { vm.testActiveTextProvider() },
                enabled = !testing,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (testing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (testing) strings.testing else strings.testActiveProvider)
            }
            testResult?.let { result ->
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (result.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }

            Text(strings.imageProviders, style = MaterialTheme.typography.titleMedium)
            if (imageProviders.isEmpty()) {
                Text(
                    text = strings.noImageProviders,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                imageProviders.forEach { profile ->
                    key(profile.id) {
                        ProviderCard(
                            profile = profile,
                            strings = strings,
                            onSetActive = { vm.setActiveProvider(profile.id) },
                            onEdit = {
                                presetSeed = null
                                addingKind = null
                                editingProvider = profile
                            },
                            onDelete = { pendingDelete = profile }
                        )
                    }
                }
            }

            Text(strings.voiceProviders, style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.voiceProviderHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(strings.presetsLabel, style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        voicePresetsFor().forEach { preset ->
                            AssistChip(
                                onClick = {
                                    presetSeed = preset
                                    editingProvider = null
                                    addingKind = "voice"
                                },
                                label = { Text(preset.name) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            presetSeed = null
                            editingProvider = null
                            addingKind = "voice"
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.addVoiceProvider)
                    }
                }
            }
            if (voiceProviders.isEmpty()) {
                Text(
                    text = strings.noVoiceProviders,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                voiceProviders.forEach { profile ->
                    key(profile.id) {
                        ProviderCard(
                            profile = profile,
                            strings = strings,
                            onSetActive = { vm.setActiveProvider(profile.id) },
                            onEdit = {
                                presetSeed = null
                                addingKind = null
                                editingProvider = profile
                            },
                            onDelete = { pendingDelete = profile }
                        )
                    }
                }
            }

            Text(strings.ttsSourceSection, style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ChoiceChip(
                    text = strings.ttsSourceAi,
                    selected = settings.ttsSource != "device"
                ) { vm.setTtsSource("ai") }
                ChoiceChip(
                    text = strings.ttsSourceDevice,
                    selected = settings.ttsSource == "device"
                ) { vm.setTtsSource("device") }
            }
            if (settings.ttsSource != "device" && activeVoice == null) {
                Text(
                    text = strings.errNoVoiceProvider,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text(strings.voiceTestSection, style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = voiceSample,
                        onValueChange = { voiceSample = it },
                        label = { Text(strings.voiceSampleLabel) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            stopTest()
                            vm.testVoiceProvider(voiceSample)
                        },
                        enabled = !voiceTest.testing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (voiceTest.testing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.testing)
                        } else {
                            Text(strings.testVoiceButton)
                        }
                    }
                    voiceTest.message?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (voiceTest.ok == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    val testPath = voiceTest.filePath
                    if (voiceTest.ok == true && testPath != null && File(testPath).exists()) {
                        TextButton(onClick = { toggleTestPlay(testPath) }) {
                            Text(if (playingTest) strings.stop else strings.play)
                        }
                    }
                }
            }

            Text(strings.imageSourceSection, style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ChoiceChip(
                    text = strings.imageSourcePollinations,
                    selected = settings.imageSource != "provider"
                ) { vm.setImageSource("pollinations") }
                ChoiceChip(
                    text = strings.imageSourceProvider,
                    selected = settings.imageSource == "provider"
                ) { vm.setImageSource("provider") }
            }
            if (settings.imageSource == "provider" && activeImage == null) {
                Text(
                    text = strings.errNoActiveImage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text(strings.appearanceSection, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(strings.themeSystem, settings.themeMode == "system") { vm.setTheme("system") }
                ChoiceChip(strings.themeLight, settings.themeMode == "light") { vm.setTheme("light") }
                ChoiceChip(strings.themeDark, settings.themeMode == "dark") { vm.setTheme("dark") }
            }

            Text(strings.languageSection, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(strings.langMsa, settings.language == "ar") { vm.setLanguage("ar") }
                ChoiceChip(strings.langEnglish, settings.language == "en") { vm.setLanguage("en") }
            }

            HorizontalDivider()
            Text(strings.comingSoonTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                text = strings.comingSoonBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (editingProvider != null || addingKind != null) {
        val existing = editingProvider
        val kind = addingKind ?: "text"
        val seed = presetSeed
        key(existing?.id ?: -1L, kind, seed?.name) {
            ProviderDialog(
                strings = strings,
                existing = existing,
                initialKind = kind,
                seed = seed,
                onDismiss = {
                    editingProvider = null
                    addingKind = null
                    presetSeed = null
                },
                onSave = { id, name, baseUrl, model, apiKey, voice, providerKind ->
                    vm.saveProviderProfile(id, name, baseUrl, model, apiKey, voice, providerKind)
                    editingProvider = null
                    addingKind = null
                    presetSeed = null
                }
            )
        }
    }

    pendingDelete?.let { profile ->
        ConfirmDeleteDialog(
            title = strings.delete,
            detail = profile.name,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                vm.deleteProvider(profile)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun ProviderCard(
    profile: ProviderProfile,
    strings: UiStrings,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 6.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.name, style = MaterialTheme.typography.titleMedium)
                    val subtitle = if (profile.kind == "voice" && profile.voice.isNotBlank()) {
                        profile.model + " • " + profile.voice
                    } else {
                        profile.model + " • " + strings.providerKindLabel(profile.kind)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (profile.baseUrl.isNotBlank()) {
                        Text(
                            text = profile.baseUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (profile.isActive) {
                    Text(
                        text = strings.activeBadge,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!profile.isActive) {
                    TextButton(onClick = onSetActive) { Text(strings.setActive) }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = strings.delete)
                }
            }
        }
    }
}

@Composable
private fun ProviderDialog(
    strings: UiStrings,
    existing: ProviderProfile?,
    initialKind: String,
    seed: ProviderPreset?,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String, String, String, String) -> Unit
) {
    var kind by remember { mutableStateOf(existing?.kind ?: initialKind) }
    var providerName by remember { mutableStateOf(existing?.name ?: seed?.name ?: "") }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: seed?.baseUrl ?: "") }
    var model by remember { mutableStateOf(existing?.model ?: seed?.model ?: "") }
    var voice by remember { mutableStateOf(existing?.voice ?: seed?.voice ?: "") }
    var apiKey by remember { mutableStateOf(existing?.let { SecretBox.decrypt(it.apiKeyEnc) } ?: "") }
    var showKey by remember { mutableStateOf(false) }
    val kindOptions = listOf(
        "text" to strings.kindText,
        "image" to strings.kindImage,
        "voice" to strings.kindVoice
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addProvider else strings.editProvider) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectorField(
                    label = strings.fieldProviderKind,
                    selectedText = strings.providerKindLabel(kind),
                    options = kindOptions,
                    onSelect = { kind = it },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = providerName,
                    onValueChange = { providerName = it },
                    label = { Text(strings.fieldProviderName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text(strings.fieldBaseUrl) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text(strings.fieldModel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (kind == "voice") {
                    OutlinedTextField(
                        value = voice,
                        onValueChange = { voice = it },
                        label = { Text(strings.fieldVoice) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = strings.voiceHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(strings.fieldApiKey) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) {
                            Text(if (showKey) strings.hide else strings.show)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(existing?.id ?: 0L, providerName, baseUrl, model, apiKey, voice, kind) },
                enabled = providerName.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank() &&
                    (kind != "voice" || voice.isNotBlank())
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(text) })
}
