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

data class ConversationTurn(val role: String, val content: String)

/**
 * Intelligent Tony Stark JARVIS conversational brain:
 * 1) Executes instant multi-step intents locally with zero latency (smart home, phone,
 *    Accessibility, memory, stock/ETF signals, free realistic video generation).
 * 2) When the user asks a conversational question, knowledge query, or open-ended task,
 *    calls the configured BYO LLM (OpenAI / Claude / Gemini / Ollama) OR falls back to
 *    Pollinations free zero-key conversational AI endpoint so Vera ALWAYS replies intelligently!
 */
object RemoteLlmEngine {

    private const val TIMEOUT_MS = 14000
    private const val FREE_OPENAI_ENDPOINT = "https://text.pollinations.ai/openai"

    suspend fun respond(
        prompt: String,
        settings: AppSettings,
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        reviews: List<CustomerReview>,
        businessName: String,
        memorySummary: String = "None saved yet.",
        history: List<ConversationTurn> = emptyList()
    ): AiEngineResponse {
        val localResult = LocalIntentEngine.process(prompt, devices, scenes, reviews, businessName)
        val hasDirectAction = localResult.commands.isNotEmpty() || localResult.isAuthoritativeLocalReply

        // Fast-path: instant deterministic actions speak right away with Tony Stark boss tone!
        if (hasDirectAction) {
            return localResult
        }

        // Conversational / open-ended question -> always ask a real LLM (user key OR free zero-key!)
        val forceTamil = settings.strictTamilReplies || settings.voiceLanguageTag == "ta-IN"
        val systemPrompt = buildJarvisSystemPrompt(devices, scenes, businessName, memorySummary, forceTamil)
        val provider = settings.aiProvider

        val remoteReply = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    provider == AiProvider.OPENAI && settings.aiApiKey.isNotBlank() ->
                        callOpenAiCompatible(settings.aiBaseUrl.ifBlank { provider.defaultBaseUrl }, settings.aiModel, settings.aiApiKey, systemPrompt, history, prompt)
                    provider == AiProvider.OLLAMA ->
                        callOpenAiCompatible(settings.aiBaseUrl.ifBlank { provider.defaultBaseUrl }, settings.aiModel, "", systemPrompt, history, prompt)
                    provider == AiProvider.ANTHROPIC && settings.aiApiKey.isNotBlank() ->
                        callAnthropic(settings, systemPrompt, history, prompt)
                    provider == AiProvider.GEMINI && settings.aiApiKey.isNotBlank() ->
                        callGemini(settings, systemPrompt, history, prompt)
                    else ->
                        // Zero-key free live conversational AI so Vera replies intelligently out of the box!
                        callFreePollinationsChat(systemPrompt, history, prompt)
                }
            }.getOrNull()
        }

        return if (!remoteReply.isNullOrBlank()) {
            AiEngineResponse(
                replyText = cleanForSpeech(remoteReply),
                commands = localResult.commands,
                providerLabel = if (provider != AiProvider.OFFLINE_LOCAL && settings.aiApiKey.isNotBlank()) provider.displayName else "Vera AI"
            )
        } else {
            localResult
        }
    }

    private fun buildJarvisSystemPrompt(
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        businessName: String,
        memorySummary: String,
        forceTamil: Boolean
    ): String {
        val activeDevices = devices.count { it.isOn }
        val sceneNames = scenes.joinToString { it.name }
        val languageRule = if (forceTamil) {
            "- IMPORTANT: ALWAYS reply in natural spoken Tamil (தமிழ் script) addressing the user as 'பாஸ்' (boss). Do NOT reply in English unless they explicitly ask for English."
        } else {
            "- Match the user's language (English or Tamil). Address the user naturally as 'boss' or 'sir'."
        }
        return """
            You are VERA — Tony Stark's JARVIS-inspired personal AI voice assistant for Android.
            Personality: calm, sharp, loyal, confident, slightly witty, zero fluff, crisp spoken sentences.
            Rules:
            $languageRule
            - Keep replies concise (1 to 3 crisp spoken sentences) suitable for instant voice playback — NO markdown bullets, NO asterisks, NO emojis.
            - Never say "As an AI language model" or robotic disclaimers.
            - Live context: $activeDevices/${devices.size} smart home devices active. Scenes: $sceneNames. Store: $businessName.
            - Saved user memories: $memorySummary
        """.trimIndent()
    }

    private fun cleanForSpeech(raw: String): String = raw
        .replace(Regex("[*_#`>\\[\\]]+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(420)

    private fun callFreePollinationsChat(
        systemPrompt: String,
        history: List<ConversationTurn>,
        userPrompt: String
    ): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", systemPrompt))
        history.takeLast(6).forEach { turn ->
            messages.put(JSONObject().put("role", turn.role).put("content", turn.content))
        }
        messages.put(JSONObject().put("role", "user").put("content", userPrompt))

        val body = JSONObject()
            .put("model", "openai")
            .put("messages", messages)
            .put("temperature", 0.6)
        val raw = httpPost(FREE_OPENAI_ENDPOINT, mapOf("Content-Type" to "application/json"), body.toString())
        val trimmed = raw.trim()
        return if (trimmed.startsWith("{")) {
            JSONObject(trimmed)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        } else {
            trimmed
        }
    }

    private fun callOpenAiCompatible(
        baseUrl: String,
        model: String,
        apiKey: String,
        systemPrompt: String,
        history: List<ConversationTurn>,
        userPrompt: String
    ): String {
        val base = baseUrl.trimEnd('/')
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", systemPrompt))
        history.takeLast(8).forEach { turn ->
            messages.put(JSONObject().put("role", turn.role).put("content", turn.content))
        }
        messages.put(JSONObject().put("role", "user").put("content", userPrompt))

        val body = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", 0.5)
        val headers = mutableMapOf("Content-Type" to "application/json")
        if (apiKey.isNotBlank()) headers["Authorization"] = "Bearer $apiKey"
        val raw = httpPost("$base/chat/completions", headers, body.toString())
        return JSONObject(raw)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }

    private fun callAnthropic(
        settings: AppSettings,
        systemPrompt: String,
        history: List<ConversationTurn>,
        userPrompt: String
    ): String {
        val base = settings.aiBaseUrl.ifBlank { settings.aiProvider.defaultBaseUrl }.trimEnd('/')
        val messages = JSONArray()
        history.takeLast(8).forEach { turn ->
            messages.put(JSONObject().put("role", if (turn.role == "assistant") "assistant" else "user").put("content", turn.content))
        }
        messages.put(JSONObject().put("role", "user").put("content", userPrompt))

        val body = JSONObject()
            .put("model", settings.aiModel.ifBlank { settings.aiProvider.defaultModel })
            .put("max_tokens", 280)
            .put("system", systemPrompt)
            .put("messages", messages)
        val headers = mapOf(
            "Content-Type" to "application/json",
            "x-api-key" to settings.aiApiKey,
            "anthropic-version" to "2023-06-01"
        )
        val raw = httpPost("$base/messages", headers, body.toString())
        return JSONObject(raw).getJSONArray("content").getJSONObject(0).getString("text")
    }

    private fun callGemini(
        settings: AppSettings,
        systemPrompt: String,
        history: List<ConversationTurn>,
        userPrompt: String
    ): String {
        val base = settings.aiBaseUrl.ifBlank { settings.aiProvider.defaultBaseUrl }.trimEnd('/')
        val model = settings.aiModel.ifBlank { settings.aiProvider.defaultModel }
        val contents = JSONArray()
        history.takeLast(8).forEach { turn ->
            contents.put(
                JSONObject()
                    .put("role", if (turn.role == "assistant") "model" else "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.content)))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
        )
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contents)
        val raw = httpPost(
            "$base/models/$model:generateContent?key=${settings.aiApiKey}",
            mapOf("Content-Type" to "application/json"),
            body.toString()
        )
        return JSONObject(raw)
            .getJSONArray("candidates")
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
