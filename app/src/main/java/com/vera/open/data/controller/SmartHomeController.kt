package com.vera.open.data.controller

import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.SmartDevice

data class ControllerResult<out T>(
    val ok: Boolean,
    val data: T? = null,
    val message: String = ""
)

interface SmartHomeController {
    suspend fun testConnection(settings: AppSettings): ControllerResult<String>
    suspend fun fetchDevices(settings: AppSettings): ControllerResult<List<SmartDevice>>
    suspend fun setSwitch(settings: AppSettings, device: SmartDevice, turnOn: Boolean): ControllerResult<Unit>
    suspend fun setDimmer(settings: AppSettings, device: SmartDevice, brightness: Int): ControllerResult<Unit>
    suspend fun setLock(settings: AppSettings, device: SmartDevice, locked: Boolean): ControllerResult<Unit>
    suspend fun setThermostat(
        settings: AppSettings,
        device: SmartDevice,
        targetTemp: Float,
        mode: HvacMode
    ): ControllerResult<Unit>
}

object SimulatedController : SmartHomeController {
    override suspend fun testConnection(settings: AppSettings): ControllerResult<String> {
        return ControllerResult(true, "Simulator active", "Connected to Vera Demo Simulator (local, zero hardware needed).")
    }

    override suspend fun fetchDevices(settings: AppSettings): ControllerResult<List<SmartDevice>> {
        return ControllerResult(true, emptyList(), "Using local simulated state.")
    }

    override suspend fun setSwitch(settings: AppSettings, device: SmartDevice, turnOn: Boolean): ControllerResult<Unit> {
        return ControllerResult(true, Unit, "${device.name} turned ${if (turnOn) "ON" else "OFF"}.")
    }

    override suspend fun setDimmer(settings: AppSettings, device: SmartDevice, brightness: Int): ControllerResult<Unit> {
        return ControllerResult(true, Unit, "${device.name} dimmed to ${brightness.coerceIn(0, 100)}%.")
    }

    override suspend fun setLock(settings: AppSettings, device: SmartDevice, locked: Boolean): ControllerResult<Unit> {
        return ControllerResult(true, Unit, "${device.name} ${if (locked) "locked" else "unlocked"}.")
    }

    override suspend fun setThermostat(
        settings: AppSettings,
        device: SmartDevice,
        targetTemp: Float,
        mode: HvacMode
    ): ControllerResult<Unit> {
        return ControllerResult(true, Unit, "${device.name} set to ${"%.1f".format(targetTemp)}°C (${mode.name}).")
    }
}

fun estimatePowerWatts(device: SmartDevice): Int = when (device.type) {
    DeviceType.LIGHT -> if (device.isOn) (8 + (device.brightness * 0.45f)).toInt() else 0
    DeviceType.THERMOSTAT -> if (device.isOn && device.hvacMode != HvacMode.OFF) 780 else 0
    DeviceType.CAMERA -> if (device.isOn) 7 else 0
    DeviceType.PLUG -> if (device.isOn) 65 else 0
    DeviceType.LOCK -> 1
    DeviceType.SENSOR -> 0
}
