package com.vera.open.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.vera.open.data.model.EventSeverity
import com.vera.open.data.model.SmartDevice
import com.vera.open.data.model.TriggerType
import com.vera.open.ui.VeraUiState
import com.vera.open.ui.components.SectionHeader
import com.vera.open.ui.components.StatusPill
import com.vera.open.ui.components.VeraCard
import com.vera.open.ui.theme.VeraAmber
import com.vera.open.ui.theme.VeraCoral
import com.vera.open.ui.theme.VeraEmerald
import com.vera.open.ui.theme.VeraSky

@Composable
fun ScenesScreen(
    uiState: VeraUiState,
    onRunScene: (String) -> Unit,
    onToggleScene: (String) -> Unit,
    onDeleteScene: (String) -> Unit,
    onAddScene: (String, String, TriggerType, String, List<String>, Boolean) -> Unit
) {
    val snap = uiState.snapshot
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Automations & Scenes",
                subtitle = "Schedule, voice, and sensor-driven routines",
                trailing = {
                    Button(onClick = { showCreateDialog = true }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
        }

        items(snap.scenes, key = { it.id }) { scene ->
            VeraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            val icon = when (scene.triggerType) {
                                TriggerType.TIME -> Icons.Rounded.Schedule
                                TriggerType.SENSOR -> Icons.Rounded.Sensors
                                TriggerType.VOICE -> Icons.Rounded.Mic
                                TriggerType.MANUAL -> Icons.Rounded.TouchApp
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(scene.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    scene.triggerSummary,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Switch(checked = scene.isEnabled, onCheckedChange = { onToggleScene(scene.id) })
                    }

                    Text(
                        scene.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${scene.actions.size} actions · Last: ${scene.lastRunLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onDeleteScene(scene.id) }) {
                                Icon(Icons.Rounded.Delete, "Delete scene", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(onClick = { onRunScene(scene.id) }) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run")
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(
                title = "Activity & Security Log",
                subtitle = "Unified home, AI & business audit trail"
            )
        }

        items(snap.events.take(12), key = { it.id }) { event ->
            val color = when (event.severity) {
                EventSeverity.SUCCESS -> VeraEmerald
                EventSeverity.WARNING -> VeraCoral
                EventSeverity.INFO -> VeraSky
            }
            VeraCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(label = event.category.name, color = color)
                            Text(
                                event.timestampLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(event.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            event.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showCreateDialog) {
        CreateSceneDialog(
            devices = snap.devices,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc, triggerType, summary, ids, turnOn ->
                onAddScene(name, desc, triggerType, summary, ids, turnOn)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateSceneDialog(
    devices: List<SmartDevice>,
    onDismiss: () -> Unit,
    onCreate: (String, String, TriggerType, String, List<String>, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var triggerSummary by remember { mutableStateOf("Daily at 08:30 PM") }
    var triggerType by remember { mutableStateOf(TriggerType.TIME) }
    var turnOn by remember { mutableStateOf(true) }
    val selectedIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Automation Scene") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Scene Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TriggerType.entries.forEach { t ->
                        FilterChip(
                            selected = triggerType == t,
                            onClick = { triggerType = t },
                            label = { Text(t.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = triggerSummary,
                    onValueChange = { triggerSummary = it },
                    label = { Text("Trigger Condition") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = turnOn, onClick = { turnOn = true }, label = { Text("Turn ON") })
                    FilterChip(selected = !turnOn, onClick = { turnOn = false }, label = { Text("Turn OFF / Lock") })
                }
                Text("Select Devices", style = MaterialTheme.typography.labelLarge)
                devices.take(5).forEach { dev ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = selectedIds.contains(dev.id),
                            onCheckedChange = { checked ->
                                if (checked) selectedIds.add(dev.id) else selectedIds.remove(dev.id)
                            }
                        )
                        Text("${dev.name} (${dev.room})", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, description, triggerType, triggerSummary, selectedIds.toList(), turnOn) },
                enabled = name.isNotBlank() && selectedIds.isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
