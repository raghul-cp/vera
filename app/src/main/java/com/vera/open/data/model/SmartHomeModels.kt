package com.vera.open.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class DeviceType {
    LIGHT,
    LOCK,
    THERMOSTAT,
    CAMERA,
    SENSOR,
    PLUG
}

@Serializable
enum class HvacMode {
    OFF,
    COOL,
    HEAT,
    AUTO
}

@Serializable
enum class TriggerType {
    MANUAL,
    TIME,
    SENSOR,
    VOICE
}

@Serializable
enum class EventCategory {
    HOME,
    SECURITY,
    AI,
    BUSINESS
}

@Serializable
enum class EventSeverity {
    INFO,
    SUCCESS,
    WARNING
}

@Serializable
data class SmartDevice(
    val id: String,
    val name: String,
    val room: String,
    val type: DeviceType,
    val isOn: Boolean = false,
    val brightness: Int = 80,
    val colorTempK: Int = 3600,
    val isLocked: Boolean = true,
    val currentTemp: Float = 24.0f,
    val targetTemp: Float = 22.0f,
    val hvacMode: HvacMode = HvacMode.COOL,
    val motionDetected: Boolean = false,
    val isRecording: Boolean = true,
    val batteryPct: Int? = null,
    val powerWatts: Int = 0,
    val online: Boolean = true,
    val lastUpdatedLabel: String = "Just now"
)

@Serializable
data class SceneAction(
    val deviceId: String,
    val deviceName: String,
    val action: String,
    val value: String = ""
)

@Serializable
data class AutomationScene(
    val id: String,
    val name: String,
    val description: String,
    val triggerType: TriggerType,
    val triggerSummary: String,
    val isEnabled: Boolean = true,
    val actions: List<SceneAction> = emptyList(),
    val lastRunLabel: String = "Never"
)

@Serializable
data class ActivityEvent(
    val id: String,
    val timestampLabel: String,
    val category: EventCategory,
    val title: String,
    val detail: String,
    val severity: EventSeverity = EventSeverity.INFO
)

@Serializable
data class EnergyPoint(
    val label: String,
    val kwh: Float
)
