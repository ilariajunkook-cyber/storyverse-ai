package com.storyverse.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9A2FF),
    onPrimary = Color(0xFF241B4D),
    primaryContainer = Color(0xFF3A2E6E),
    onPrimaryContainer = Color(0xFFE7DEFF),
    secondary = Color(0xFF8FD3FF),
    background = Color(0xFF121016),
    onBackground = Color(0xFFE8E2EE),
    surface = Color(0xFF17141D),
    onSurface = Color(0xFFE8E2EE),
    surfaceVariant = Color(0xFF2A2433),
    onSurfaceVariant = Color(0xFFCFC6DB),
    errorContainer = Color(0xFF5C1F24),
    onErrorContainer = Color(0xFFFFDAD9)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B3FD1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7DEFF),
    onPrimaryContainer = Color(0xFF1F1440),
    secondary = Color(0xFF00699B),
    background = Color(0xFFFAF8FD),
    onBackground = Color(0xFF1C1B20),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B20),
    surfaceVariant = Color(0xFFEEE8F5),
    onSurfaceVariant = Color(0xFF4A4458),
    errorContainer = Color(0xFFFFDAD9),
    onErrorContainer = Color(0xFF3B0710)
)

@Composable
fun StoryVerseTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
