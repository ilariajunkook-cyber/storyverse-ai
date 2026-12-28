package com.storyverse.ai.ui.screens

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.db.StoryCharacter
import com.storyverse.ai.data.db.StoryNote
import com.storyverse.ai.ui.AppViewModel
import com.storyverse.ai.ui.ScriptGenState
import com.storyverse.ai.ui.components.ConfirmDeleteDialog
import com.storyverse.ai.ui.components.ScreenScaffold
import com.storyverse.ai.ui.components.SelectorField
import com.storyverse.ai.ui.strings.LocalStrings
import com.storyverse.ai.ui.strings.UiStrings
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(vm: AppViewModel, projectId: Long, onBack: () -> Unit) {
    val strings = LocalStrings.current
    val projectFlow = remember(projectId) { vm.observeProject(projectId) }
    val project by projectFlow.collectAsStateWithLifecycle(initialValue = null)
    var tab by rememberSaveable { mutableIntStateOf(0) }

    ScreenScaffold(title = project?.title ?: "", onBack = onBack) { padding ->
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
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(strings.tabScript, maxLines = 1) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(strings.tabCharacters, maxLines = 1) })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(strings.tabMemory, maxLines = 1) })
                    Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text(strings.tabScenes, maxLines = 1) })
                }
                when (tab) {
                    0 -> ScriptTab(vm, current, strings)
                    1 -> CharactersTab(vm, current, strings)
                    2 -> MemoryTab(vm, current, strings)
                    else -> ScenesTab(vm, current, strings)
                }
            }
        }
    }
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
                onSave = { name, description, appearance, notes ->
                    if (existing == null) {
                        vm.addCharacter(project.id, name, description, appearance, notes)
                    } else {
                        vm.updateCharacter(
                            existing.copy(
                                name = name,
                                description = description,
                                appearance = appearance,
                                notes = notes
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
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var appearance by remember { mutableStateOf(existing?.appearance ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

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
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, description, appearance, notes) },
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
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Scene?>(null) }
    var pendingDelete by remember { mutableStateOf<Scene?>(null) }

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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sceneList, key = { it.id }) { s ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.sceneWord + " " + s.orderIndex + " — " + s.title,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = strings.sceneStatusLabel(s.status),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (s.description.isNotBlank()) {
                                    Text(
                                        text = s.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { editing = s }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.edit)
                            }
                            IconButton(onClick = { pendingDelete = s }) {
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
            Icon(Icons.Default.Add, contentDescription = strings.addScene)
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
                onSave = { title, description, status ->
                    if (existing == null) {
                        vm.addScene(project.id, title, description, status)
                    } else {
                        vm.updateScene(existing.copy(title = title, description = description, status = status))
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
                vm.deleteScene(s)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun SceneDialog(
    strings: UiStrings,
    existing: Scene?,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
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
                onClick = { onSave(title, description, status) },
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
