package com.vera.open.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.vera.open.data.model.AiProvider
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.ControllerMode
import com.vera.open.data.model.ThemeMode
import com.vera.open.ui.VeraUiState
import com.vera.open.ui.components.SectionHeader
import com.vera.open.ui.components.StatusPill
import com.vera.open.ui.components.VeraCard
import com.vera.open.ui.theme.VeraEmerald

@Composable
fun SettingsScreen(
    uiState: VeraUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectAiProvider: (AiProvider) -> Unit,
    onTestController: () -> Unit,
    onExportJson: () -> Unit,
    onDismissExport: () -> Unit,
    onResetDemo: () -> Unit
) {
    val settings = uiState.snapshot.settings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings & Open Integrations",
                subtitle = "Zero lock-in · Local-first · BYO Controller & AI"
            )
        }

        // Smart Home Controller Adapter
        item {
            VeraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Smart Home Controller Adapter", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ControllerMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.controllerMode == mode,
                                onClick = {
                                    val defaultUrl = when (mode) {
                                        ControllerMode.SIMULATED -> ""
                                        ControllerMode.VERA_LUUP -> "http://192.168.1.50:3480"
                                        ControllerMode.HOME_ASSISTANT -> "http://homeassistant.local:8123"
                                    }
                                    onUpdateSettings { it.copy(controllerMode = mode, controllerBaseUrl = defaultUrl) }
                                },
                                label = { Text(mode.displayName) }
                            )
                        }
                    }
                    Text(
                        settings.controllerMode.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (settings.controllerMode != ControllerMode.SIMULATED) {
                        OutlinedTextField(
                            value = settings.controllerBaseUrl,
                            onValueChange = { url -> onUpdateSettings { it.copy(controllerBaseUrl = url) } },
                            label = { Text("Controller Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (settings.controllerMode == ControllerMode.HOME_ASSISTANT) {
                        OutlinedTextField(
                            value = settings.controllerToken,
                            onValueChange = { tok -> onUpdateSettings { it.copy(controllerToken = tok) } },
                            label = { Text("Long-Lived Access Token") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = onTestController,
                        enabled = !uiState.isTestingConnection
                    ) {
                        if (uiState.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Test & Sync Controller")
                    }
                }
            }
        }

        // AI Provider Configuration
        item {
            VeraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI Provider (Bring Your Own Key / Local)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = settings.aiProvider == provider,
                                onClick = { onSelectAiProvider(provider) },
                                label = { Text(provider.displayName) }
                            )
                        }
                    }
                    if (settings.aiProvider != AiProvider.OFFLINE_LOCAL) {
                        OutlinedTextField(
                            value = settings.aiBaseUrl,
                            onValueChange = { v -> onUpdateSettings { it.copy(aiBaseUrl = v) } },
                            label = { Text("API Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = settings.aiModel,
                            onValueChange = { v -> onUpdateSettings { it.copy(aiModel = v) } },
                            label = { Text("Model Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (settings.aiProvider != AiProvider.OLLAMA) {
                            OutlinedTextField(
                                value = settings.aiApiKey,
                                onValueChange = { v -> onUpdateSettings { it.copy(aiApiKey = v) } },
                                label = { Text("API Key (stored locally on device)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        StatusPill(label = "100% Offline · English & Tamil Intents", color = VeraEmerald)
                    }
                }
            }
        }

        // Voice, Security & Theme
        item {
            VeraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice, Security & Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.voiceLanguageTag == "en-US",
                            onClick = { onUpdateSettings { it.copy(voiceLanguageTag = "en-US") } },
                            label = { Text("English (en-US)") }
                        )
                        FilterChip(
                            selected = settings.voiceLanguageTag == "ta-IN",
                            onClick = { onUpdateSettings { it.copy(voiceLanguageTag = "ta-IN") } },
                            label = { Text("தமிழ் (ta-IN)") }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Speak AI Replies (TTS)", style = MaterialTheme.typography.bodyLarge)
                            Text("Read Vera's responses aloud", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.ttsEnabled,
                            onCheckedChange = { onUpdateSettings { s -> s.copy(ttsEnabled = it) } }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require PIN to Unlock Doors", style = MaterialTheme.typography.bodyLarge)
                            Text("Protects smart locks (default demo PIN: 1234)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.confirmSensitiveActions,
                            onCheckedChange = { onUpdateSettings { s -> s.copy(confirmSensitiveActions = it) } }
                        )
                    }
                    OutlinedTextField(
                        value = settings.securityPin,
                        onValueChange = { p -> if (p.length <= 6 && p.all { it.isDigit() }) onUpdateSettings { it.copy(securityPin = p) } },
                        label = { Text("Security PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.displayName) }
                            )
                        }
                    }
                }
            }
        }

        // Data Portability & Open Source Info
        item {
            VeraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Data & Open-Source License", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onExportJson) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(onClick = onResetDemo) {
                            Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset Demo")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Code, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Vera Open v1.0.0 · MIT License · No ads, no tracking",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (uiState.exportedJsonPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissExport,
            title = { Text("Exported State Snapshot (JSON)") },
            text = {
                Text(
                    text = uiState.exportedJsonPreview.take(2500),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .height(300.dp)
                        .verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                Button(onClick = onDismissExport) { Text("Close") }
            }
        )
    }
}
