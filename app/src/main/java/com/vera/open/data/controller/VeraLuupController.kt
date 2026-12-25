package com.vera.open.data.controller

import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.SmartDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Adapter for local Vera / MiOS / Ezlo controllers speaking the Luup HTTP API (port 3480).
 * Reference endpoints:
 * - GET  /data_request?id=lu_sdata&output_format=json
 * - GET  /data_request?id=lu_action&DeviceNum=<id>&serviceId=...&action=...
 */
object VeraLuupController : SmartHomeController {

    private const val TIMEOUT_MS = 4500

    override suspend fun testConnection(settings: AppSettings): ControllerResult<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = normalizeBaseUrl(settings.controllerBaseUrl)
                val body = httpGet("$base/data_request?id=lu_sdata&output_format=json")
                val parsed = parseSdata(body)
                ControllerResult(
                    ok = true,
                    data = "Vera Luup reachable",
                    message = "Connected to Vera controller (${parsed.size} devices discovered)."
                )
            }.getOrElse { err ->
                ControllerResult(false, null, "Could not reach Vera Luup API: ${err.message}")
            }
        }

    override suspend fun fetchDevices(settings: AppSettings): ControllerResult<List<SmartDevice>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = normalizeBaseUrl(settings.controllerBaseUrl)
                val body = httpGet("$base/data_request?id=lu_sdata&output_format=json")
                val devices = parseSdata(body)
                ControllerResult(true, devices, "Synced ${devices.size} devices from Vera Luup.")
            }.getOrElse { err ->
                ControllerResult(false, null, "Sync failed: ${err.message}")
            }
        }

    override suspend fun setSwitch(
        settings: AppSettings,
        device: SmartDevice,
        turnOn: Boolean
    ): ControllerResult<Unit> = sendAction(
        baseUrl = settings.controllerBaseUrl,
        deviceNum = device.id.removePrefix("vera_"),
        serviceId = "urn:upnp-org:serviceId:SwitchPower1",
        action = "SetTarget",
        paramKey = "newTargetValue",
        paramValue = if (turnOn) "1" else "0"
    )

    override suspend fun setDimmer(
        settings: AppSettings,
        device: SmartDevice,
        brightness: Int
    ): ControllerResult<Unit> = sendAction(
        baseUrl = settings.controllerBaseUrl,
        deviceNum = device.id.removePrefix("vera_"),
        serviceId = "urn:upnp-org:serviceId:Dimming1",
        action = "SetLoadLevelTarget",
        paramKey = "newLoadlevelTarget",
        paramValue = brightness.coerceIn(0, 100).toString()
    )

    override suspend fun setLock(
        settings: AppSettings,
        device: SmartDevice,
        locked: Boolean
    ): ControllerResult<Unit> = sendAction(
        baseUrl = settings.controllerBaseUrl,
        deviceNum = device.id.removePrefix("vera_"),
        serviceId = "urn:micasaverde-com:serviceId:DoorLock1",
        action = "SetTarget",
        paramKey = "newTargetValue",
        paramValue = if (locked) "1" else "0"
    )

    override suspend fun setThermostat(
        settings: AppSettings,
        device: SmartDevice,
        targetTemp: Float,
        mode: HvacMode
    ): ControllerResult<Unit> = sendAction(
        baseUrl = settings.controllerBaseUrl,
        deviceNum = device.id.removePrefix("vera_"),
        serviceId = "urn:upnp-org:serviceId:TemperatureSetpoint1",
        action = "SetCurrentSetpoint",
        paramKey = "NewCurrentSetpoint",
        paramValue = "%.1f".format(targetTemp)
    )

    fun parseSdata(jsonRaw: String): List<SmartDevice> {
        val root = JSONObject(jsonRaw)
        val roomsMap = mutableMapOf<Int, String>()
        val roomsArray = root.optJSONArray("rooms")
        if (roomsArray != null) {
            for (i in 0 until roomsArray.length()) {
                val room = roomsArray.optJSONObject(i) ?: continue
                roomsMap[room.optInt("id")] = room.optString("name", "General")
            }
        }
        val devicesArray = root.optJSONArray("devices") ?: return emptyList()
        val result = mutableListOf<SmartDevice>()
        for (i in 0 until devicesArray.length()) {
            val item = devicesArray.optJSONObject(i) ?: continue
            val id = item.optInt("id", i + 1)
            val category = item.optInt("category", 0)
            val type = when (category) {
                2, 3 -> DeviceType.LIGHT
                7 -> DeviceType.LOCK
                5 -> DeviceType.THERMOSTAT
                6 -> DeviceType.CAMERA
                4 -> DeviceType.SENSOR
                else -> DeviceType.PLUG
            }
            val roomName = roomsMap[item.optInt("room")] ?: "General"
            val statusInt = item.optString("status", "0").toIntOrNull() ?: 0
            val levelInt = item.optString("level", "0").toIntOrNull() ?: 0
            val lockedInt = item.optString("locked", "1").toIntOrNull() ?: 1
            val temp = item.optString("temperature", "24").toFloatOrNull() ?: 24f
            val setpoint = item.optString("heatsp", item.optString("coolsp", "22")).toFloatOrNull() ?: 22f
            val watts = item.optString("watts", "0").toIntOrNull() ?: 0
            val battery = if (item.has("batterylevel")) item.optString("batterylevel").toIntOrNull() else null

            result.add(
                SmartDevice(
                    id = "vera_$id",
                    name = item.optString("name", "Device $id"),
                    room = roomName,
                    type = type,
                    isOn = statusInt == 1 || levelInt > 0,
                    brightness = if (type == DeviceType.LIGHT) levelInt.coerceIn(0, 100) else 80,
                    isLocked = lockedInt == 1,
                    currentTemp = temp,
                    targetTemp = setpoint,
                    powerWatts = watts,
                    batteryPct = battery,
                    lastUpdatedLabel = "Synced"
                )
            )
        }
        return result
    }

    private suspend fun sendAction(
        baseUrl: String,
        deviceNum: String,
        serviceId: String,
        action: String,
        paramKey: String,
        paramValue: String
    ): ControllerResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeBaseUrl(baseUrl)
            val encService = URLEncoder.encode(serviceId, "UTF-8")
            val encAction = URLEncoder.encode(action, "UTF-8")
            val encValue = URLEncoder.encode(paramValue, "UTF-8")
            val url = "$base/data_request?id=lu_action&output_format=json&DeviceNum=$deviceNum" +
                "&serviceId=$encService&action=$encAction&$paramKey=$encValue"
            httpGet(url)
            ControllerResult(true, Unit, "Action sent to Vera device $deviceNum.")
        }.getOrElse { err ->
            ControllerResult(false, null, "Vera Luup action failed: ${err.message}")
        }
    }

    private fun normalizeBaseUrl(raw: String): String =
        raw.trim().trimEnd('/').ifBlank { "http://192.168.1.50:3480" }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            body
        } finally {
            conn.disconnect()
        }
    }
}
