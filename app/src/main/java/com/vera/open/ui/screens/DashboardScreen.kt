package com.vera.open.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.ReviewStatus
import com.vera.open.data.model.SmartDevice
import com.vera.open.ui.VeraUiState
import com.vera.open.ui.components.EnergyBarChart
import com.vera.open.ui.components.SectionHeader
import com.vera.open.ui.components.StatusPill
import com.vera.open.ui.components.VeraCard
import com.vera.open.ui.theme.VeraAmber
import com.vera.open.ui.theme.VeraCoral
import com.vera.open.ui.theme.VeraEmerald
import com.vera.open.ui.theme.VeraSky

@Composable
fun DashboardScreen(
    uiState: VeraUiState,
    onSelectRoom: (String) -> Unit,
    onToggleDevice: (String) -> Unit,
    onSetBrightness: (String, Int) -> Unit,
    onSetThermostat: (String, Float, HvacMode?) -> Unit,
    onAcknowledgeMotion: (String) -> Unit,
    onToggleSecurityArmed: () -> Unit,
    onRunScene: (String) -> Unit,
    onAddDevice: (String, String, DeviceType) -> Unit,
    onOpenAiTab: () -> Unit,
    onOpenBusinessTab: () -> Unit
) {
    val snap = uiState.snapshot
    val rooms = remember(snap.devices) {
        listOf("All") + snap.devices.map { it.room }.distinct().sorted()
    }
    val filteredDevices = remember(snap.devices, uiState.selectedRoom) {
        if (uiState.selectedRoom == "All") snap.devices else snap.devices.filter { it.room == uiState.selectedRoom }
    }
    val activeCount = snap.devices.count { it.isOn }
    val totalWatts = snap.devices.sumOf { it.powerWatts }
    val pendingReviews = snap.reviews.count { it.status == ReviewStatus.PENDING }
    val motionAlerts = snap.devices.count { it.motionDetected }

    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0A3A35), Color(0xFF10242A), Color(0xFF141E24))
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = snap.profile.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "Vera Open Hub · ${snap.settings.controllerMode.displayName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFB7D3D0)
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenAiTab() },
                            color = VeraEmerald.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = VeraEmerald, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ask AI", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            label = if (snap.settings.securityArmed) "Armed" else "Home Mode",
                            color = if (snap.settings.securityArmed) VeraEmerald else VeraSky,
                            modifier = Modifier.clickable { onToggleSecurityArmed() }
                        )
                        if (motionAlerts > 0) {
                            StatusPill(label = "$motionAlerts Motion Alert", color = VeraCoral)
                        }
                        StatusPill(
                            label = "AI Score ${snap.profile.aiSearchScore}%",
                            color = VeraAmber,
                            modifier = Modifier.clickable { onOpenBusinessTab() }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMiniMetric("Active", "$activeCount/${snap.devices.size}", Modifier.weight(1f))
                        HeroMiniMetric("Power", "$totalWatts W", Modifier.weight(1f))
                        HeroMiniMetric("Reviews", "$pendingReviews due", Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick Automation Scenes Carousel
        item {
            SectionHeader(
                title = "Quick Scenes",
                subtitle = "One-tap routines for home & store"
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(snap.scenes, key = { it.id }) { scene ->
                    Surface(
                        modifier = Modifier
                            .width(156.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onRunScene(scene.id) },
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "${scene.actions.size} actions",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = scene.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1
                            )
                            Text(
                                text = scene.triggerSummary,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Room Filter + Add Device
        item {
            SectionHeader(
                title = "Connected Devices",
                subtitle = "${filteredDevices.size} device(s) in ${uiState.selectedRoom}",
                trailing = {
                    TextButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rooms.forEach { room ->
                    FilterChip(
                        selected = uiState.selectedRoom == room,
                        onClick = { onSelectRoom(room) },
                        label = { Text(room) }
                    )
                }
            }
        }

        // Device Cards
        items(filteredDevices, key = { it.id }) { device ->
            DeviceControlCard(
                device = device,
                onToggle = { onToggleDevice(device.id) },
                onSetBrightness = { onSetBrightness(device.id, it) },
                onSetThermostat = { t, m -> onSetThermostat(device.id, t, m) },
                onAcknowledgeMotion = { onAcknowledgeMotion(device.id) }
            )
        }

        // Energy Analytics Card
        item {
            VeraCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val weeklyTotal = snap.energySeries.sumOf { it.kwh.toDouble() }
                    SectionHeader(
                        title = "Energy Usage (7 Days)",
                        subtitle = "Estimated %.1f kWh total".format(weeklyTotal),
                        trailing = {
                            StatusPill(label = "$totalWatts W live", color = MaterialTheme.colorScheme.primary)
                        }
                    )
                    EnergyBarChart(points = snap.energySeries)
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showAddDialog) {
        AddDeviceDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, room, type ->
                onAddDevice(name, room, type)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun HeroMiniMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color(0xFFB7D3D0))
            Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DeviceControlCard(
    device: SmartDevice,
    onToggle: () -> Unit,
    onSetBrightness: (Int) -> Unit,
    onSetThermostat: (Float, HvacMode?) -> Unit,
    onAcknowledgeMotion: () -> Unit
) {
    val (icon, accent) = deviceIconAndColor(device)
    val isActive = if (device.type == DeviceType.LOCK) device.isLocked else device.isOn

    VeraCard(highlightBorder = device.motionDetected || (device.type == DeviceType.LOCK && !device.isLocked)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = if (isActive) 0.2f else 0.09f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(device.name, style = MaterialTheme.typography.titleMedium)
                        val meta = buildList {
                            add(device.room)
                            if (device.powerWatts > 0) add("${device.powerWatts} W")
                            if (device.batteryPct != null) add("${device.batteryPct}% bat")
                            if (device.type == DeviceType.CAMERA) add(if (device.isRecording) "REC" else "Idle")
                        }.joinToString(" · ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when (device.type) {
                    DeviceType.LOCK -> {
                        OutlinedButton(onClick = onToggle) {
                            Icon(
                                if (device.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = if (device.isLocked) VeraEmerald else VeraAmber
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (device.isLocked) "Locked" else "Unlocked")
                        }
                    }
                    DeviceType.SENSOR -> {
                        StatusPill(
                            label = if (device.motionDetected) "Motion" else "Clear",
                            color = if (device.motionDetected) VeraCoral else VeraEmerald
                        )
                    }
                    else -> {
                        Switch(checked = device.isOn, onCheckedChange = { onToggle() })
                    }
                }
            }

            // Dimmer slider for lights
            if (device.type == DeviceType.LIGHT && device.isOn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Brightness",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(68.dp)
                    )
                    Slider(
                        value = device.brightness.toFloat(),
                        onValueChange = { onSetBrightness(it.toInt()) },
                        valueRange = 5f..100f,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${device.brightness}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        modifier = Modifier.width(40.dp)
                    )
                }
            }

            // Thermostat controls
            if (device.type == DeviceType.THERMOSTAT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Room ${"%.1f".format(device.currentTemp)}°C  →  Target ${"%.1f".format(device.targetTemp)}°C",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSetThermostat(device.targetTemp - 0.5f, null) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Remove, "Decrease")
                        }
                        IconButton(
                            onClick = { onSetThermostat(device.targetTemp + 0.5f, null) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Rounded.Add, "Increase")
                        }
                    }
                }
            }

            // Camera motion banner
            if (device.type == DeviceType.CAMERA && device.motionDetected) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VeraCoral.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, null, tint = VeraCoral, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Motion detected in ${device.room}", style = MaterialTheme.typography.labelLarge, color = VeraCoral)
                    }
                    TextButton(onClick = onAcknowledgeMotion) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}

private fun deviceIconAndColor(device: SmartDevice): Pair<ImageVector, Color> = when (device.type) {
    DeviceType.LIGHT -> Icons.Rounded.Lightbulb to if (device.isOn) VeraAmber else Color(0xFF7B8E95)
    DeviceType.LOCK -> (if (device.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen) to (if (device.isLocked) VeraEmerald else VeraCoral)
    DeviceType.THERMOSTAT -> Icons.Rounded.AcUnit to if (device.isOn) VeraSky else Color(0xFF7B8E95)
    DeviceType.CAMERA -> Icons.Rounded.Videocam to if (device.motionDetected) VeraCoral else VeraEmerald
    DeviceType.SENSOR -> Icons.Rounded.Sensors to if (device.motionDetected) VeraCoral else VeraSky
    DeviceType.PLUG -> Icons.Rounded.PowerSettingsNew to if (device.isOn) VeraEmerald else Color(0xFF7B8E95)
}

@Composable
private fun AddDeviceDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, DeviceType) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Showroom") }
    var selectedType by remember { mutableStateOf(DeviceType.LIGHT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Smart Device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Device Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Zone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Type", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeviceType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onAdd(name, room, selectedType) }, enabled = name.isNotBlank()) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
