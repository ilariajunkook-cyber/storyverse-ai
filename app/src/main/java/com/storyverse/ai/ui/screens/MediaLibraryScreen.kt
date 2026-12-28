package com.storyverse.ai.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.storyverse.ai.data.MediaEntry
import com.storyverse.ai.ui.AppViewModel
import com.storyverse.ai.ui.components.ConfirmDeleteDialog
import com.storyverse.ai.ui.components.ScreenScaffold
import com.storyverse.ai.ui.components.VideoPreviewDialog
import com.storyverse.ai.ui.strings.LocalStrings
import java.io.File

@Composable
fun MediaLibraryScreen(vm: AppViewModel) {
    val strings = LocalStrings.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val providers by vm.providers.collectAsStateWithLifecycle()
    val items by vm.mediaItems.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refreshMedia() }

    var voiceText by rememberSaveable { mutableStateOf("") }
    var voiceLang by rememberSaveable { mutableStateOf("ar") }
    LaunchedEffect(settings.language) {
        if (voiceText.isBlank()) {
            voiceLang = if (settings.language.startsWith("en")) "en" else "ar"
        }
    }

    var playingPath by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var pendingDelete by remember { mutableStateOf<MediaEntry?>(null) }
    var previewPath by remember { mutableStateOf<String?>(null) }

    fun stopPlayback() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        playingPath = null
    }

    fun togglePlay(entry: MediaEntry) {
        if (playingPath == entry.path) {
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
            mp.setDataSource(entry.path)
            mp.prepare()
            mp.setOnCompletionListener { stopPlayback() }
            mp.start()
            player = mp
            playingPath = entry.path
        } catch (e: Exception) {
            runCatching { mp.release() }
            player = null
            playingPath = null
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    val activeVoice = providers.firstOrNull { it.kind == "voice" && it.isActive }
    val usingDeviceVoice = settings.ttsSource == "device"
    val sourceLine = when {
        usingDeviceVoice -> strings.deviceVoiceLabel
        activeVoice != null -> activeVoice.name + " • " + activeVoice.model + " • " + activeVoice.voice
        else -> strings.errNoVoiceProvider
    }

    val imageEntries = items.filter { it.kind == "image" }
    val audioEntries = items.filter { it.kind == "audio" }
    val videoEntries = items.filter { it.kind == "video" }
    val imageGroups = imageEntries.groupBy { it.projectTitle }
    val audioGroups = audioEntries.groupBy { it.projectTitle }
    val videoGroups = videoEntries.groupBy { it.projectTitle }

    ScreenScaffold(title = strings.tabMedia) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(strings.voiceStudioTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = strings.voiceStudioSource + ": " + sourceLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (usingDeviceVoice || activeVoice != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        OutlinedTextField(
                            value = voiceText,
                            onValueChange = { voiceText = it },
                            label = { Text(strings.voiceTextLabel) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = voiceLang == "ar",
                                onClick = { voiceLang = "ar" },
                                label = { Text(strings.voiceArabic) }
                            )
                            FilterChip(
                                selected = voiceLang == "en",
                                onClick = { voiceLang = "en" },
                                label = { Text(strings.voiceEnglish) }
                            )
                        }
                        Button(
                            onClick = { vm.generateVoiceText(voiceText, voiceLang) },
                            enabled = !voiceState.generating && voiceText.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (voiceState.generating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.generatingVoice)
                            } else {
                                Text(if (usingDeviceVoice) strings.generateVoiceDevice else strings.generateVoiceAi)
                            }
                        }
                        voiceState.error?.let { err ->
                            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        voiceState.message?.let { msg ->
                            Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (items.isEmpty()) {
                item {
                    Text(
                        text = strings.mediaEmpty,
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (imageEntries.isNotEmpty()) {
                item {
                    Text(strings.mediaImages, style = MaterialTheme.typography.titleMedium)
                }
                imageGroups.forEach { (projectTitle, group) ->
                    item {
                        Text(
                            text = projectTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(group, key = { it.path }) { entry ->
                        ImageRow(
                            entry = entry,
                            stringsDelete = strings.delete,
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }

            if (audioEntries.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(strings.mediaAudio, style = MaterialTheme.typography.titleMedium)
                }
                audioGroups.forEach { (projectTitle, group) ->
                    item {
                        Text(
                            text = projectTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(group, key = { it.path }) { entry ->
                        AudioRow(
                            entry = entry,
                            strings = strings,
                            isPlaying = playingPath == entry.path,
                            onPlay = { togglePlay(entry) },
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }

            if (videoEntries.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(strings.mediaVideos, style = MaterialTheme.typography.titleMedium)
                }
                videoGroups.forEach { (projectTitle, group) ->
                    item {
                        Text(
                            text = projectTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(group, key = { it.path }) { entry ->
                        VideoRow(
                            entry = entry,
                            stringsPreview = strings.videoPreview,
                            stringsDelete = strings.delete,
                            onPreview = { previewPath = entry.path },
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        ConfirmDeleteDialog(
            title = strings.mediaDeleteConfirm,
            detail = entry.name,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                if (playingPath == entry.path) stopPlayback()
                if (previewPath == entry.path) previewPath = null
                vm.deleteMedia(entry)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    previewPath?.let { path ->
        VideoPreviewDialog(path = path, onDismiss = { previewPath = null })
    }
}

@Composable
private fun ImageRow(entry: MediaEntry, stringsDelete: String, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = File(entry.path),
                contentDescription = entry.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.projectTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringsDelete)
            }
        }
    }
}

@Composable
private fun AudioRow(
    entry: MediaEntry,
    strings: com.storyverse.ai.ui.strings.UiStrings,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.projectTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onPlay) {
                Text(if (isPlaying) strings.stop else strings.play)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = strings.delete)
            }
        }
    }
}

@Composable
private fun VideoRow(
    entry: MediaEntry,
    stringsPreview: String,
    stringsDelete: String,
    onPreview: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.projectTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onPreview) {
                Text(stringsPreview)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringsDelete)
            }
        }
    }
}
