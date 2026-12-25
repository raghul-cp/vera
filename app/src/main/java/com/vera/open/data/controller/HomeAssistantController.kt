package com.vera.open.data.controller

import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.SmartDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Adapter for Home Assistant REST API.
 * Uses Bearer Long-Lived Access Token configured in Settings.
 */
object HomeAssistantController : SmartHomeController {

    private const val TIMEOUT_MS = 4500

    override suspend fun testConnection(settings: AppSettings): ControllerResult<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = normalizeBaseUrl(settings.controllerBaseUrl)
                val body = httpRequest("$base/api/", "GET", settings.controllerToken)
                val msg = JSONObject(body).optString("message", "API running.")
                ControllerResult(true, msg, "Connected to Home Assistant: $msg")
            }.getOrElse { err ->
                ControllerResult(false, null, "Home Assistant connection failed: ${err.message}")
            }
        }

    override suspend fun fetchDevices(settings: AppSettings): ControllerResult<List<SmartDevice>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = normalizeBaseUrl(settings.controllerBaseUrl)
                val body = httpRequest("$base/api/states", "GET", settings.controllerToken)
                val devices = parseStates(body)
                ControllerResult(true, devices, "Synced ${devices.size} entities from Home Assistant.")
            }.getOrElse { err ->
                ControllerResult(false, null, "Sync failed: ${err.message}")
            }
        }

    override suspend fun setSwitch(
        settings: AppSettings,
        device: SmartDevice,
        turnOn: Boolean
    ): ControllerResult<Unit> {
        val domain = device.id.substringBefore('.').ifBlank { "switch" }
        val service = if (turnOn) "turn_on" else "turn_off"
        val payload = JSONObject().put("entity_id", device.id)
        return callService(settings, domain, service, payload)
    }

    override suspend fun setDimmer(
        settings: AppSettings,
        device: SmartDevice,
        brightness: Int
    ): ControllerResult<Unit> {
        val haBrightness = (brightness.coerceIn(0, 100) * 255) / 100
        val payload = JSONObject()
            .put("entity_id", device.id)
            .put("brightness", haBrightness)
        return callService(settings, "light", "turn_on", payload)
    }

    override suspend fun setLock(
        settings: AppSettings,
        device: SmartDevice,
        locked: Boolean
    ): ControllerResult<Unit> {
        val service = if (locked) "lock" else "unlock"
        val payload = JSONObject().put("entity_id", device.id)
        return callService(settings, "lock", service, payload)
    }

    override suspend fun setThermostat(
        settings: AppSettings,
        device: SmartDevice,
        targetTemp: Float,
        mode: HvacMode
    ): ControllerResult<Unit> {
        val payload = JSONObject()
            .put("entity_id", device.id)
            .put("temperature", targetTemp.toDouble())
        return callService(settings, "climate", "set_temperature", payload)
    }

    fun parseStates(jsonRaw: String): List<SmartDevice> {
        val arr = JSONArray(jsonRaw)
        val result = mutableListOf<SmartDevice>()
        for (i in 0 until arr.length()) {
            val entity = arr.optJSONObject(i) ?: continue
            val entityId = entity.optString("entity_id")
            val domain = entityId.substringBefore('.')
            val type = when (domain) {
                "light" -> DeviceType.LIGHT
                "lock" -> DeviceType.LOCK
                "climate" -> DeviceType.THERMOSTAT
                "camera" -> DeviceType.CAMERA
                "binary_sensor", "sensor" -> DeviceType.SENSOR
                "switch" -> DeviceType.PLUG
                else -> continue
            }
            val state = entity.optString("state")
            val attrs = entity.optJSONObject("attributes") ?: JSONObject()
            val friendlyName = attrs.optString("friendly_name", entityId)
            val brightnessRaw = attrs.optInt("brightness", 204)
            val brightnessPct = ((brightnessRaw * 100f) / 255f).toInt().coerceIn(0, 100)
            val currentTemp = attrs.optDouble("current_temperature", 24.0).toFloat()
            val targetTemp = attrs.optDouble("temperature", 22.0).toFloat()
            val battery = if (attrs.has("battery_level")) attrs.optInt("battery_level") else null

            result.add(
                SmartDevice(
                    id = entityId,
                    name = friendlyName,
                    room = domain.replaceFirstChar { it.uppercase() },
                    type = type,
                    isOn = state == "on" || state == "cool" || state == "heat" || state == "auto" || state == "recording",
                    brightness = brightnessPct,
                    isLocked = state == "locked",
                    currentTemp = currentTemp,
                    targetTemp = targetTemp,
                    batteryPct = battery,
                    motionDetected = state == "detected",
                    lastUpdatedLabel = "Synced"
                )
            )
        }
        return result
    }

    private suspend fun callService(
        settings: AppSettings,
        domain: String,
        service: String,
        payload: JSONObject
    ): ControllerResult<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeBaseUrl(settings.controllerBaseUrl)
            httpRequest("$base/api/services/$domain/$service", "POST", settings.controllerToken, payload.toString())
            ControllerResult(true, Unit, "Sent $domain.$service.")
        }.getOrElse { err ->
            ControllerResult(false, null, "Home Assistant call failed: ${err.message}")
        }
    }

    private fun normalizeBaseUrl(raw: String): String =
        raw.trim().trimEnd('/').ifBlank { "http://homeassistant.local:8123" }

    private fun httpRequest(urlString: String, method: String, token: String, body: String? = null): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Content-Type", "application/json")
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (body != null) {
                doOutput = true
            }
        }
        return try {
            if (body != null) {
                conn.outputStream.bufferedWriter().use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            response
        } finally {
            conn.disconnect()
        }
    }
}
