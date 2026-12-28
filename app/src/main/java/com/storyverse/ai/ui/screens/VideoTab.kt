package com.storyverse.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.storyverse.ai.data.db.Project
import com.storyverse.ai.data.db.Scene
import com.storyverse.ai.data.video.VideoComposer
import com.storyverse.ai.ui.AppViewModel
import com.storyverse.ai.ui.VideoExportState
import com.storyverse.ai.ui.components.VideoPreviewDialog
import com.storyverse.ai.ui.strings.UiStrings
import java.io.File
import kotlin.math.roundToInt

@Composable
fun VideoTab(vm: AppViewModel, project: Project, strings: UiStrings) {
    val flow = remember(project.id) { vm.observeScenes(project.id) }
    val sceneList by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val states by vm.videoStates.collectAsStateWithLifecycle()
    val state = states[project.id] ?: VideoExportState()
    var previewPath by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.videoLocalNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (sceneList.isEmpty()) {
            Text(
                text = strings.videoNoScenes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(strings.videoTimelineTitle, style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sceneList.sortedBy { it.orderIndex }.forEachIndexed { idx, scene ->
                        TimelineRow(scene = scene, index = idx, strings = strings)
                    }
                }
            }

            Button(
                onClick = { vm.exportVideo(project.id) },
                enabled = !state.exporting,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.exporting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.videoExporting)
                } else {
                    Text(strings.videoExport)
                }
            }

            if (state.exporting) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = (state.progress * 100).roundToInt().coerceIn(0, 100).toString() + "%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            state.error?.let { err ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        modifier = Modifier.padding(12.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            state.message?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }

            val videoPath = state.videoPath
            if (videoPath != null && File(videoPath).exists()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.videoFileSaved,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(File(videoPath).name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = videoPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val srtPath = state.srtPath
                        if (srtPath != null && File(srtPath).exists()) {
                            Text(
                                text = strings.videoSrtSaved,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(File(srtPath).name, style = MaterialTheme.typography.bodyMedium)
                        }
                        OutlinedButton(
                            onClick = { previewPath = videoPath },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.videoPreview)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    previewPath?.let { path ->
        VideoPreviewDialog(path = path, onDismiss = { previewPath = null })
    }
}

@Composable
private fun TimelineRow(scene: Scene, index: Int, strings: UiStrings) {
    val imageFile = remember(scene.imagePath) {
        if (scene.imagePath.isNotBlank()) File(scene.imagePath) else null
    }
    val hasImage = imageFile != null && imageFile.exists()
    val durationMs = remember(scene.audioPath, scene.orderIndex) { VideoComposer.sceneDurationMs(scene) }
    val seconds = (durationMs / 1000.0).roundToInt().coerceAtLeast(1)
    val hasAudio = scene.audioPath.isNotBlank() && File(scene.audioPath).exists()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (hasImage && imageFile != null) {
            AsyncImage(
                model = imageFile,
                contentDescription = scene.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = strings.sceneWord + " " + scene.orderIndex + ": " + scene.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = strings.videoDurationLabel + ": " + seconds + " " + strings.videoSecondsSuffix + " • " +
                    (if (hasAudio) strings.videoHasAudio else strings.videoNoAudio),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (hasImage) strings.videoHasImage else strings.videoNoImage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
