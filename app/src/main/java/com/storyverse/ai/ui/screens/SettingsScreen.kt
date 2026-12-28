package com.storyverse.ai.ui.screens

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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.storyverse.ai.ui.AppViewModel
import com.storyverse.ai.ui.components.ScreenScaffold
import com.storyverse.ai.ui.strings.LocalStrings

private data class ProviderPreset(val name: String, val baseUrl: String, val model: String)

private fun presetsFor(lang: String): List<ProviderPreset> {
    val localLabel = if (lang.startsWith("en")) "Ollama (local, edit IP)" else "Ollama (محلي، عدّل IP)"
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
            name = localLabel,
            baseUrl = "http://192.168.1.100:11434/v1",
            model = "llama3.1"
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel) {
    val strings = LocalStrings.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val testing by vm.testing.collectAsStateWithLifecycle()
    val testResult by vm.testResult.collectAsStateWithLifecycle()
    val saved by vm.providerSaved.collectAsStateWithLifecycle()

    var providerName by rememberSaveable(settings.providerName) { mutableStateOf(settings.providerName) }
    var baseUrl by rememberSaveable(settings.baseUrl) { mutableStateOf(settings.baseUrl) }
    var model by rememberSaveable(settings.model) { mutableStateOf(settings.model) }
    var apiKey by rememberSaveable(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var showKey by rememberSaveable { mutableStateOf(false) }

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
                        presetsFor(strings.lang).forEach { preset ->
                            AssistChip(
                                onClick = {
                                    providerName = preset.name
                                    baseUrl = preset.baseUrl
                                    model = preset.model
                                    vm.clearProviderSaved()
                                },
                                label = { Text(preset.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = providerName,
                        onValueChange = {
                            providerName = it
                            vm.clearProviderSaved()
                        },
                        label = { Text(strings.fieldProviderName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = {
                            baseUrl = it
                            vm.clearProviderSaved()
                        },
                        label = { Text(strings.fieldBaseUrl) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = {
                            model = it
                            vm.clearProviderSaved()
                        },
                        label = { Text(strings.fieldModel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = {
                            apiKey = it
                            vm.clearProviderSaved()
                        },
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { vm.saveProvider(providerName, baseUrl, model, apiKey) }) {
                            Text(strings.saveProvider)
                        }
                        if (saved) {
                            Spacer(Modifier.width(12.dp))
                            Text(strings.savedOk, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    OutlinedButton(
                        onClick = { vm.testConnection(providerName, baseUrl, model, apiKey) },
                        enabled = !testing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (testing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (testing) strings.testing else strings.testConnection)
                    }
                    testResult?.let { result ->
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(text) })
}
