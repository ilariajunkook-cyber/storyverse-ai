package com.storyverse.ai.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.db.StoryCharacter
import com.storyverse.ai.data.db.StoryNote
import com.storyverse.ai.ui.AppViewModel
import com.storyverse.ai.ui.AutoDirectorState
import com.storyverse.ai.ui.GenState
import com.storyverse.ai.ui.ScriptGenState
import com.storyverse.ai.ui.components.ConfirmDeleteDialog
import com.storyverse.ai.ui.components.ScreenScaffold
import com.storyverse.ai.ui.components.SelectorField
import com.storyverse.ai.ui.strings.LocalStrings
import com.storyverse.ai.ui.strings.UiStrings
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(vm: AppViewModel, projectId: Long, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val projectFlow = remember(projectId) { vm.observeProject(projectId) }
    val project by projectFlow.collectAsStateWithLifecycle(initialValue = null)
    val directorStates by vm.directorStates.collectAsStateWithLifecycle()
    val directorState = directorStates[projectId]
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showDirectorDialog by remember { mutableStateOf(false) }

    ScreenScaffold(
        title = project?.title ?: "",
        onBack = onBack,
        actions = {
            IconButton(onClick = {
                showDirectorDialog = true
                if (directorState?.running != true) {
                    vm.runAutoDirector(projectId)
                }
            }) {
                Icon(Icons.Default.PlayArrow, contentDescription = strings.autoDirector)
            }
        }
    ) { padding ->
        val current = project
        if (current == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(strings.tabScript, maxLines = 1) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(strings.tabCharacters, maxLines = 1) })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(strings.tabMemory, maxLines = 1) })
                    Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text(strings.tabScenes, maxLines = 1) })
                    Tab(selected = tab == 4, onClick = { tab = 4 }, text = { Text(strings.videoTab, maxLines = 1) })
                }
                when (tab) {
                    0 -> ScriptTab(vm, current, strings)
                    1 -> CharactersTab(vm, current, strings)
                    2 -> MemoryTab(vm, current, strings)
                    3 -> ScenesTab(vm, current, strings)
                    else -> VideoTab(vm, current, strings)
                }
            }
        }
    }

    if (showDirectorDialog) {
        AutoDirectorDialog(
            strings = strings,
            state = directorState,
            onDismiss = {
                if (directorState?.running != true) showDirectorDialog = false
            }
        )
    }
}

@Composable
private fun AutoDirectorDialog(
    strings: UiStrings,
    state: AutoDirectorState?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.autoDirector) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.generating)
                    }
                } else {
                    state.steps.forEach { step ->
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = strings.directorStatusLabel(step.status),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when (step.status) {
                                        "error" -> MaterialTheme.colorScheme.error
                                        "done", "running" -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            if (step.detail.isNotBlank()) {
                                Text(
                                    text = step.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (step.status == "error") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (state.running) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.statusRunning, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (state.error != null && state.steps.none { it.status == "error" }) {
                        Text(
                            text = state.error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (state?.running != true) {
                TextButton(onClick = onDismiss) { Text(strings.close) }
            }
        }
    )
}

@Composable
private fun ScriptTab(vm: AppViewModel, project: Project, strings: UiStrings) {
    val states by vm.scriptStates.collectAsStateWithLifecycle()
    val state = states[project.id] ?: ScriptGenState()
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = strings.premiseLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = project.premise.ifBlank { strings.noPremise },
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.typeLabel(project.type) + " • " + strings.languageLabel(project.language) + " • " + project.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = { vm.generateScript(project) },
            enabled = !state.generating,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.generating) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(strings.generating)
            } else {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (project.script.isBlank()) strings.generateScript else strings.regenerateScript)
            }
        }

        state.error?.let { err ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    modifier = Modifier.padding(14.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        state.message?.let { msg ->
            Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }

        if (project.script.isBlank()) {
            Text(
                text = strings.scriptEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = strings.tabScript,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(project.script))
                    copied = true
                }) {
                    Text(if (copied) strings.copied else strings.copy)
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        text = project.script,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CharactersTab(vm: AppViewModel, project: Project, strings: UiStrings) {
    val flow = remember(project.id) { vm.observeCharacters(project.id) }
    val chars by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<StoryCharacter?>(null) }
    var pendingDelete by remember { mutableStateOf<StoryCharacter?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (chars.isEmpty()) {
            Text(
                text = strings.charactersEmpty,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(chars, key = { it.id }) { c ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                if (c.description.isNotBlank()) {
                                    Text(c.description, style = MaterialTheme.typography.bodySmall)
                                }
                                if (c.appearance.isNotBlank()) {
                                    Text(
                                        text = strings.fieldAppearance + ": " + c.appearance,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (c.notes.isNotBlank()) {
                                    Text(
                                        text = c.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (c.voice.isNotBlank()) {
                                    Text(
                                        text = strings.fieldVoice + ": " + c.voice,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(onClick = { editing = c }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.edit)
                            }
                            IconButton(onClick = { pendingDelete = c }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete)
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addCharacter)
        }
    }

    if (showAdd || editing != null) {
        val existing = editing
        key(existing?.id ?: -1L) {
            CharacterDialog(
                strings = strings,
                existing = existing,
                onDismiss = {
                    showAdd = false
                    editing = null
                },
                onSave = { name, description, appearance, notes, voice ->
                    if (existing == null) {
                        vm.addCharacter(project.id, name, description, appearance, notes, voice)
                    } else {
                        vm.updateCharacter(
                            existing.copy(
                                name = name,
                                description = description,
                                appearance = appearance,
                                notes = notes,
                                voice = voice
                            )
                        )
                    }
                    showAdd = false
                    editing = null
                }
            )
        }
    }

    pendingDelete?.let { c ->
        ConfirmDeleteDialog(
            title = strings.delete,
            detail = c.name,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                vm.deleteCharacter(c)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun CharacterDialog(
    strings: UiStrings,
    existing: StoryCharacter?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var appearance by remember { mutableStateOf(existing?.appearance ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var voice by remember { mutableStateOf(existing?.voice ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addCharacter else strings.editCharacter) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.fieldName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.fieldDescription) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = appearance,
                    onValueChange = { appearance = it },
                    label = { Text(strings.fieldAppearance) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.fieldNotes) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = voice,
                    onValueChange = { voice = it },
                    label = { Text(strings.fieldCharVoice) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, description, appearance, notes, voice) },
                enabled = name.isNotBlank()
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

@Composable
private fun MemoryTab(vm: AppViewModel, project: Project, strings: UiStrings) {
    val flow = remember(project.id) { vm.observeNotes(project.id) }
    val notes by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<StoryNote?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (notes.isEmpty()) {
            Text(
                text = strings.notesEmpty,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.id }) { n ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.noteKindLabel(n.kind),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(n.content, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = { pendingDelete = n }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete)
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addNote)
        }
    }

    if (showAdd) {
        NoteDialog(
            strings = strings,
            onDismiss = { showAdd = false },
            onSave = { kind, content ->
                vm.addNote(project.id, kind, content)
                showAdd = false
            }
        )
    }

    pendingDelete?.let { n ->
        ConfirmDeleteDialog(
            title = strings.delete,
            detail = n.content,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                vm.deleteNote(n)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun NoteDialog(
    strings: UiStrings,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var kind by remember { mutableStateOf("fact") }
    var content by remember { mutableStateOf("") }
    val kindOptions = listOf(
        "fact" to strings.kindFact,
        "rule" to strings.kindRule,
        "event" to strings.kindEvent,
        "world" to strings.kindWorld
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addNote) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectorField(
                    label = strings.fieldKind,
                    selectedText = strings.noteKindLabel(kind),
                    options = kindOptions,
                    onSelect = { kind = it },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(strings.fieldContent) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(kind, content) },
                enabled = content.isNotBlank()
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

@Composable
private fun ScenesTab(vm: AppViewModel, project: Project, strings: UiStrings) {
    val flow = remember(project.id) { vm.observeScenes(project.id) }
    val sceneList by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val genStates by vm.sceneGenStates.collectAsStateWithLifecycle()
    val genState = genStates[project.id] ?: GenState()
    val imageStates by vm.sceneImageStates.collectAsStateWithLifecycle()
    val audioStates by vm.sceneAudioStates.collectAsStateWithLifecycle()
    val bulkStates by vm.bulkAudioStates.collectAsStateWithLifecycle()
    val bulkState = bulkStates[project.id] ?: GenState()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val deviceVoice = settings.ttsSource == "device"
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Scene?>(null) }
    var pendingDelete by remember { mutableStateOf<Scene?>(null) }
    var playingPath by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopPlayback() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        playingPath = null
    }

    fun togglePlay(path: String) {
        if (playingPath == path) {
            stopPlayback()
            return
        }
        stopPlayback()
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
            mp.setOnCompletionListener { stopPlayback() }
            mp.start()
            player = mp
            playingPath = path
        } catch (e: Exception) {
            runCatching { mp.release() }
            player = null
            playingPath = null
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { vm.generateScenes(project) },
                enabled = !genState.generating,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (genState.generating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.generatingScenes)
                } else {
                    Text(strings.generateScenes)
                }
            }
            OutlinedButton(
                onClick = { vm.synthesizeAllDialogue(project) },
                enabled = !bulkState.generating && sceneList.any { it.dialogue.isNotBlank() },
                modifier = Modifier.fillMaxWidth()
            ) {
                if (bulkState.generating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    val progress = bulkState.message
                    Text(if (!progress.isNullOrBlank()) progress else strings.synthesizingAllDialogue, maxLines = 1)
                } else {
                    Text(strings.synthesizeAllDialogue)
                }
            }
            genState.error?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        modifier = Modifier.padding(10.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            genState.message?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
            bulkState.error?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            bulkState.message?.takeIf { !bulkState.generating }?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            if (sceneList.isEmpty()) {
                Text(
                    text = strings.scenesEmpty,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sceneList, key = { it.id }) { s ->
                        val audioPath = s.audioPath
                        SceneCard(
                            vm = vm,
                            project = project,
                            scene = s,
                            strings = strings,
                            imageState = imageStates[s.id] ?: GenState(),
                            audioState = audioStates[s.id] ?: GenState(),
                            deviceVoice = deviceVoice,
                            audioPlaying = audioPath.isNotBlank() && playingPath == audioPath,
                            onToggleAudio = {
                                if (audioPath.isNotBlank() && File(audioPath).exists()) togglePlay(audioPath)
                            },
                            onEdit = { editing = s },
                            onDelete = { pendingDelete = s }
                        )
                    }
                }
            }
            FloatingActionButton(
                onClick = { showAdd = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addScene)
            }
        }
    }

    if (showAdd || editing != null) {
        val existing = editing
        key(existing?.id ?: -1L) {
            SceneDialog(
                strings = strings,
                existing = existing,
                onDismiss = {
                    showAdd = false
                    editing = null
                },
                onSave = { title, description, visualPrompt, dialogue, status ->
                    if (existing == null) {
                        vm.addScene(project.id, title, description, status, visualPrompt, dialogue)
                    } else {
                        vm.updateScene(
                            existing.copy(
                                title = title,
                                description = description,
                                visualPrompt = visualPrompt,
                                dialogue = dialogue,
                                status = status
                            )
                        )
                    }
                    showAdd = false
                    editing = null
                }
            )
        }
    }

    pendingDelete?.let { s ->
        ConfirmDeleteDialog(
            title = strings.delete,
            detail = s.title,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                if (s.audioPath.isNotBlank() && playingPath == s.audioPath) stopPlayback()
                vm.deleteScene(s)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun SceneCard(
    vm: AppViewModel,
    project: Project,
    scene: Scene,
    strings: UiStrings,
    imageState: GenState,
    audioState: GenState,
    deviceVoice: Boolean,
    audioPlaying: Boolean,
    onToggleAudio: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.sceneWord + " " + scene.orderIndex + " — " + scene.title,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = strings.sceneStatusLabel(scene.status),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = strings.delete)
                }
            }
            if (scene.description.isNotBlank()) {
                Text(
                    text = scene.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (scene.dialogue.isNotBlank()) {
                Text(
                    text = strings.sceneDialogue + ": " + scene.dialogue,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (scene.imagePath.isNotBlank()) {
                val file = remember(scene.imagePath) { File(scene.imagePath) }
                if (file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = scene.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { vm.generateImageForScene(project, scene) },
                    enabled = !imageState.generating,
                    modifier = Modifier.weight(1f)
                ) {
                    if (imageState.generating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.generatingImage, maxLines = 1)
                    } else {
                        Text(strings.generateImage, maxLines = 1)
                    }
                }
                if (scene.dialogue.isNotBlank()) {
                    OutlinedButton(
                        onClick = { vm.generateAudioForScene(project, scene) },
                        enabled = !audioState.generating,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (audioState.generating) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.generatingVoice, maxLines = 1)
                        } else {
                            Text(if (deviceVoice) strings.generateVoiceDevice else strings.generateVoiceAi, maxLines = 1)
                        }
                    }
                }
            }
            imageState.error?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            imageState.message?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
            audioState.error?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            audioState.message?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
            if (scene.audioPath.isNotBlank() && File(scene.audioPath).exists()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = strings.mediaAudio + ": " + File(scene.audioPath).name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onToggleAudio) {
                        Text(if (audioPlaying) strings.stop else strings.play)
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneDialog(
    strings: UiStrings,
    existing: Scene?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var visualPrompt by remember { mutableStateOf(existing?.visualPrompt ?: "") }
    var dialogue by remember { mutableStateOf(existing?.dialogue ?: "") }
    var status by remember { mutableStateOf(existing?.status ?: "draft") }
    val statusOptions = listOf(
        "draft" to strings.statusDraft,
        "ready" to strings.statusReady,
        "done" to strings.statusDone
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addScene else strings.editScene) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.fieldTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(strings.fieldSceneDesc) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = visualPrompt,
                    onValueChange = { visualPrompt = it },
                    label = { Text(strings.sceneVisualPrompt) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dialogue,
                    onValueChange = { dialogue = it },
                    label = { Text(strings.sceneDialogue) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                SelectorField(
                    label = strings.fieldKind,
                    selectedText = strings.sceneStatusLabel(status),
                    options = statusOptions,
                    onSelect = { status = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, description, visualPrompt, dialogue, status) },
                enabled = title.isNotBlank()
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
