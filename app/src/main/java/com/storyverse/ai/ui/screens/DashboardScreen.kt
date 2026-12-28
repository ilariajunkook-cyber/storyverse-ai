package com.storyverse.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.ui.AppViewModel
import com.storyverse.ai.ui.components.ConfirmDeleteDialog
import com.storyverse.ai.ui.components.ScreenScaffold
import com.storyverse.ai.ui.components.SelectorField
import com.storyverse.ai.ui.strings.LocalStrings
import com.storyverse.ai.ui.strings.UiStrings
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(vm: AppViewModel, onOpenProject: (Long) -> Unit) {
    val strings = LocalStrings.current
    val projects by vm.projects.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Project?>(null) }

    ScreenScaffold(
        title = strings.tabProjects,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(strings.newProject) }
            )
        }
    ) { padding ->
        if (projects.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(strings.emptyProjectsTitle, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(strings.emptyProjectsBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(projects, key = { it.id }) { project ->
                    ProjectCard(
                        project = project,
                        strings = strings,
                        onClick = { onOpenProject(project.id) },
                        onDelete = { pendingDelete = project }
                    )
                }
            }
        }
    }

    if (showCreate) {
        CreateProjectDialog(
            strings = strings,
            onDismiss = { showCreate = false },
            onCreate = { title, type, premise, language, style ->
                vm.createProject(title, type, premise, language, style)
                showCreate = false
            }
        )
    }

    pendingDelete?.let { project ->
        ConfirmDeleteDialog(
            title = strings.confirmDeleteProject,
            detail = project.title,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                vm.deleteProject(project)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectCard(project: Project, strings: UiStrings, onClick: () -> Unit, onDelete: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = strings.typeLabel(project.type) + " • " + strings.languageLabel(project.language),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (project.premise.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = project.premise,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatDate(project.updatedAt, strings.lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = strings.delete,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatDate(timestamp: Long, lang: String): String {
    return try {
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale(lang)).format(Date(timestamp))
    } catch (e: Exception) {
        ""
    }
}

@Composable
private fun CreateProjectDialog(
    strings: UiStrings,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var premise by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("film") }
    var language by remember { mutableStateOf("ar") }

    val typeOptions = listOf(
        "film" to strings.typeFilm,
        "series" to strings.typeSeries,
        "anime" to strings.typeAnime,
        "manhwa" to strings.typeManhwa,
        "ad" to strings.typeAd,
        "documentary" to strings.typeDocumentary,
        "short" to strings.typeShort
    )
    val langOptions = listOf(
        "ar" to strings.langMsa,
        "ar-EG" to strings.langEgyptian,
        "en" to strings.langEnglish
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newProject) },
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
                    value = premise,
                    onValueChange = { premise = it },
                    label = { Text(strings.fieldPremise) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                SelectorField(
                    label = strings.fieldType,
                    selectedText = strings.typeLabel(type),
                    options = typeOptions,
                    onSelect = { type = it },
                    modifier = Modifier.fillMaxWidth()
                )
                SelectorField(
                    label = strings.fieldLanguage,
                    selectedText = strings.languageLabel(language),
                    options = langOptions,
                    onSelect = { language = it },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = style,
                    onValueChange = { style = it },
                    label = { Text(strings.fieldStyle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(title, type, premise, language, style) },
                enabled = title.isNotBlank()
            ) {
                Text(strings.create)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
