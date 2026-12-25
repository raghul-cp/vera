package com.vera.open.data.video

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class VideoScene(
    val index: Int,
    val narration: String,
    val visualPrompt: String,
    val durationSec: Int
)

data class StoryStoryboard(
    val title: String,
    val targetMinutes: Int,
    val scenes: List<VideoScene>,
    val isTamil: Boolean
) {
    val totalDurationSec: Int
        get() = scenes.sumOf { it.durationSec }
}

/**
 * Open-source AI story & script planner that turns any spoken topic into a
 * structured multi-scene storyboard (1 to 10 minutes) ready for MP4 rendering.
 * Uses free zero-key text generation with a reliable offline fallback builder.
 */
object StoryScriptPlanner {

    private const val FREE_OPENAI_ENDPOINT = "https://text.pollinations.ai/openai"
    private const val SECONDS_PER_SCENE = 12 // 10 min = 50 scenes, 5 min = 25 scenes, 1 min = 5 scenes

    suspend fun plan(
        topic: String,
        targetMinutes: Int,
        isTamil: Boolean,
        customApiBaseUrl: String = "",
        customModel: String = "",
        customApiKey: String = ""
    ): StoryStoryboard = withContext(Dispatchers.IO) {
        val minutes = targetMinutes.coerceIn(1, 10)
        val cleanTopic = topic.trim().ifBlank { "inspiring futuristic story of technology and courage" }
        val targetSceneCount = ((minutes * 60) / SECONDS_PER_SCENE).coerceIn(3, 50)

        // Attempt free AI story generation for the first rich batch, expanding smoothly if long-form
        val aiScenes = runCatching {
            val batchCount = targetSceneCount.coerceAtMost(12)
            val prompt = buildScriptPrompt(cleanTopic, batchCount, isTamil)
            val raw = callChat(prompt, customApiBaseUrl, customModel, customApiKey)
            parseScenesJson(raw, cleanTopic)
        }.getOrDefault(emptyList())

        val expanded = expandToTargetLength(cleanTopic, aiScenes, targetSceneCount, isTamil)
        StoryStoryboard(
            title = cleanTopic.take(64),
            targetMinutes = minutes,
            scenes = expanded,
            isTamil = isTamil
        )
    }

    private fun buildScriptPrompt(topic: String, sceneCount: Int, isTamil: Boolean): String {
        val langNote = if (isTamil) "Write narration in natural spoken Tamil (தமிழ் script). Keep visualPrompt in English for photorealism."
        else "Write narration in crisp cinematic English."
        return """
            Create a compelling $sceneCount-scene video story storyboard about: "$topic".
            $langNote
            Return ONLY a valid JSON array of $sceneCount objects, each with:
            - "narration": 1-2 engaging spoken sentences (no emojis/markdown)
            - "visualPrompt": detailed photorealistic 35mm cinematic camera description
            No extra commentary outside JSON.
        """.trimIndent()
    }

    fun parseScenesJson(raw: String, fallbackTopic: String): List<VideoScene> {
        val trimmed = raw.trim()
        val arrayText = when {
            trimmed.startsWith("[") -> trimmed
            trimmed.contains("[") && trimmed.contains("]") ->
                trimmed.substring(trimmed.indexOf('['), trimmed.lastIndexOf(']') + 1)
            else -> return emptyList()
        }
        val arr = JSONArray(arrayText)
        val out = mutableListOf<VideoScene>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val narration = obj.optString("narration").trim()
            val visual = obj.optString("visualPrompt").trim()
            if (narration.isNotBlank()) {
                out.add(
                    VideoScene(
                        index = i,
                        narration = narration,
                        visualPrompt = visual.ifBlank { "photorealistic cinematic film still, $fallbackTopic, 35mm lens, dramatic lighting" },
                        durationSec = SECONDS_PER_SCENE
                    )
                )
            }
        }
        return out
    }

    /**
     * Expands story beats into the full target duration (up to 10 minutes / 50 scenes)
     * with evolving camera angles and narrative continuity, never returning empty scenes.
     */
    fun expandToTargetLength(
        topic: String,
        seedScenes: List<VideoScene>,
        targetCount: Int,
        isTamil: Boolean
    ): List<VideoScene> {
        val angles = listOf(
            "wide establishing drone shot, dramatic golden hour lighting",
            "intimate close-up, shallow depth of field, cinematic bokeh",
            "slow tracking dolly shot, atmospheric mist and depth",
            "dramatic low-angle hero framing, rim lighting, film grain",
            "sweeping aerial pull-back, epic horizon composition",
            "moody night rain reflections, neon volumetric highlights"
        )
        val tamilBeats = listOf(
            "இந்தக் கதை $topic பற்றிய ஒரு ஆச்சரியமான பயணத்தோடு தொடங்குகிறது.",
            "ஒவ்வொரு காட்சியிலும் புதிய திருப்பமும் உண்மையான உணர்வும் வெளிப்படுகிறது.",
            "சவால்கள் வந்தாலும் விடாமுயற்சி எப்போதும் புதிய வழியைத் திறக்கிறது.",
            "அடுத்த கட்டமாக, இந்த நிகழ்வின் பின்னணியில் இருந்த முக்கிய ரகசியம் தெரியவருகிறது.",
            "இறுதியில், இந்த அனுபவம் ஒரு பெரிய மாற்றத்தை உருவாக்குகிறது."
        )
        val englishBeats = listOf(
            "Our story opens with a striking look at $topic.",
            "Every moment reveals a deeper layer of detail and momentum.",
            "As challenges rise, focus and creativity open an unexpected path.",
            "Behind the scenes, a pivotal turning point reshapes everything.",
            "In the final stretch, the vision comes together in unforgettable scale."
        )

        val out = mutableListOf<VideoScene>()
        for (i in 0 until targetCount) {
            val angle = angles[i % angles.size]
            val seed = seedScenes.getOrNull(i)
            if (seed != null) {
                out.add(seed.copy(index = i, durationSec = SECONDS_PER_SCENE))
            } else {
                val baseScene = seedScenes.getOrNull(i % seedScenes.size.coerceAtLeast(1))
                val beat = if (isTamil) tamilBeats[i % tamilBeats.size] else englishBeats[i % englishBeats.size]
                val visual = if (baseScene != null) {
                    "${baseScene.visualPrompt}, camera variation: $angle"
                } else {
                    "ultra realistic cinematic movie still, $topic, $angle, 8k photorealism"
                }
                out.add(
                    VideoScene(
                        index = i,
                        narration = baseScene?.narration?.takeIf { i < seedScenes.size * 2 } ?: beat,
                        visualPrompt = visual,
                        durationSec = SECONDS_PER_SCENE
                    )
                )
            }
        }
        return out
    }

    private fun callChat(
        prompt: String,
        customBaseUrl: String,
        customModel: String,
        customApiKey: String
    ): String {
        val url = if (customBaseUrl.isNotBlank() && customApiKey.isNotBlank()) {
            "${customBaseUrl.trimEnd('/')}/chat/completions"
        } else {
            FREE_OPENAI_ENDPOINT
        }
        val body = JSONObject()
            .put("model", customModel.ifBlank { "openai" })
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            .put("temperature", 0.65)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 9000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            if (customApiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $customApiKey")
        }
        return try {
            conn.outputStream.bufferedWriter().use { it.write(body.toString()) }
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            val raw = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            if (raw.startsWith("{")) {
                JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            } else raw
        } finally {
            conn.disconnect()
        }
    }
}
