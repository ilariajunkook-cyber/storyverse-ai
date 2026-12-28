package com.storyverse.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.storyverse.ai.BuildConfig
import com.storyverse.ai.ui.components.ScreenScaffold
import com.storyverse.ai.ui.strings.LocalStrings

@Composable
fun AboutScreen() {
    val strings = LocalStrings.current
    ScreenScaffold(title = strings.tabAbout) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("StoryVerse AI", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = strings.versionLabel + ": " + BuildConfig.VERSION_NAME,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(strings.aboutBody, style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            Text(strings.videoTab, style = MaterialTheme.typography.titleMedium)
            Text(
                text = strings.videoAboutNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()
            Text(strings.comingSoonTitle, style = MaterialTheme.typography.titleMedium)
            Text(
                text = strings.comingSoonBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = strings.freeNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
