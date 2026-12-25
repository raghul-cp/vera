package com.vera.open.data.ai

import com.vera.open.data.model.AiProvider
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.AutomationScene
import com.vera.open.data.model.CustomerReview
import com.vera.open.data.model.SmartDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pluggable LLM provider supporting OpenAI, Ollama (OpenAI-compatible), Anthropic Claude,
 * and Google Gemini REST APIs, with safe fallback to [LocalIntentEngine].
 */
object RemoteLlmEngine {

    private const val TIMEOUT_MS = 12000

    suspend fun respond(
        prompt: String,
        settings: AppSettings,
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        reviews: List<CustomerReview>,
        businessName: String
    ): AiEngineResponse {
        val localResult = LocalIntentEngine.process(prompt, devices, scenes, reviews, businessName)
        val provider = settings.aiProvider

        if (provider == AiProvider.OFFLINE_LOCAL) {
            return localResult
        }
        val needsKey = provider != AiProvider.OLLAMA
        if (needsKey && settings.aiApiKey.isBlank()) {
            return localResult.copy(
                replyText = "${localResult.replyText}\n\n(Tip: Add your ${provider.displayName} API key in Settings to enable cloud reasoning.)",
                providerLabel = "Vera Local AI (Fallback)"
            )
        }

        val systemPrompt = buildSystemPrompt(devices, scenes, reviews, businessName, localResult.commands)
        val remoteReply = withContext(Dispatchers.IO) {
            runCatching {
                when (provider) {
                    AiProvider.OPENAI, AiProvider.OLLAMA -> callOpenAiCompatible(settings, systemPrompt, prompt)
                    AiProvider.ANTHROPIC -> callAnthropic(settings, systemPrompt, prompt)
                    AiProvider.GEMINI -> callGemini(settings, systemPrompt, prompt)
                    AiProvider.OFFLINE_LOCAL -> ""
                }
            }.getOrNull()
        }

        return if (!remoteReply.isNullOrBlank()) {
            AiEngineResponse(
                replyText = remoteReply.trim(),
                commands = localResult.commands,
                providerLabel = provider.displayName
            )
        } else {
            localResult.copy(
                replyText = "${localResult.replyText}\n\n(${provider.displayName} unreachable — executed locally.)",
                providerLabel = "Vera Local AI (Fallback)"
            )
        }
    }

    private fun buildSystemPrompt(
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        reviews: List<CustomerReview>,
        businessName: String,
        plannedCommands: List<VeraCommand>
    ): String {
        val deviceSummary = devices.joinToString { "${it.name} [${it.type}, ${if (it.isOn) "ON" else "OFF"}]" }
        val sceneSummary = scenes.joinToString { it.name }
        val pendingReviews = reviews.count { it.status.name == "PENDING" }
        val actionHint = if (plannedCommands.isNotEmpty()) {
            "Local executor will apply ${plannedCommands.size} command(s)."
        } else {
            "No device command triggered."
        }
        return "You are Vera, an open-source Smart Home & Local Business AI Hub for $businessName. " +
            "Reply concisely and helpfully (match English or Tamil if user writes Tamil). " +
            "Devices: $deviceSummary. Scenes: $sceneSummary. Pending reviews: $pendingReviews. $actionHint " +
            "Never claim a review reply was posted automatically; always remind the user to approve first."
    }

    private fun callOpenAiCompatible(settings: AppSettings, systemPrompt: String, userPrompt: String): String {
        val base = settings.aiBaseUrl.ifBlank { settings.aiProvider.defaultBaseUrl }.trimEnd('/')
        val model = settings.aiModel.ifBlank { settings.aiProvider.defaultModel }
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt))
                    .put(JSONObject().put("role", "user").put("content", userPrompt))
            )
            .put("temperature", 0.4)
        val headers = mutableMapOf("Content-Type" to "application/json")
        if (settings.aiApiKey.isNotBlank()) {
            headers["Authorization"] = "Bearer ${settings.aiApiKey}"
        }
        val raw = httpPost("$base/chat/completions", headers, body.toString())
        val json = JSONObject(raw)
        return json.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
    }

    private fun callAnthropic(settings: AppSettings, systemPrompt: String, userPrompt: String): String {
        val base = settings.aiBaseUrl.ifBlank { settings.aiProvider.defaultBaseUrl }.trimEnd('/')
        val model = settings.aiModel.ifBlank { settings.aiProvider.defaultModel }
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 350)
            .put("system", systemPrompt)
            .put(
                "messages",
                JSONArray().put(JSONObject().put("role", "user").put("content", userPrompt))
            )
        val headers = mapOf(
            "Content-Type" to "application/json",
            "x-api-key" to settings.aiApiKey,
            "anthropic-version" to "2023-06-01"
        )
        val raw = httpPost("$base/messages", headers, body.toString())
        val json = JSONObject(raw)
        return json.getJSONArray("content").getJSONObject(0).getString("text")
    }

    private fun callGemini(settings: AppSettings, systemPrompt: String, userPrompt: String): String {
        val base = settings.aiBaseUrl.ifBlank { settings.aiProvider.defaultBaseUrl }.trimEnd('/')
        val model = settings.aiModel.ifBlank { settings.aiProvider.defaultModel }
        val body = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
        val raw = httpPost(
            "$base/models/$model:generateContent?key=${settings.aiApiKey}",
            mapOf("Content-Type" to "application/json"),
            body.toString()
        )
        val json = JSONObject(raw)
        return json.getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
    }

    private fun httpPost(urlString: String, headers: Map<String, String>, body: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.bufferedWriter().use { it.write(body) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            text
        } finally {
            conn.disconnect()
        }
    }
}
