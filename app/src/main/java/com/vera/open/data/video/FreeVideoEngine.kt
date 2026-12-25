package com.vera.open.data.video

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class VideoMode(val label: String) {
    FREE_CINEMATIC_FRAMES("Free AI Story MP4"),
    HF_SPACE_GRADIO("HuggingFace Space (Wan/LTX)"),
    LOCAL_VIDEO_API("Local Server (ComfyUI/GPU)")
}

sealed interface GeneratedVideoResult {
    data class Mp4File(
        val localPath: String,
        val prompt: String,
        val durationSec: Int = 0,
        val narrationScript: String = ""
    ) : GeneratedVideoResult

    data class CinematicFrames(
        val framePaths: List<String>,
        val prompt: String
    ) : GeneratedVideoResult

    data class Failed(val reason: String) : GeneratedVideoResult
}

/**
 * Self-contained open-source FREE video generator built right inside Vera (zero alternate apps!):
 * 1) Plans a full multi-scene Story/Script storyboard (1 to 10 minutes) via [StoryScriptPlanner].
 * 2) Fetches free photorealistic scene frames (Pollinations zero-key; procedural fallback offline).
 * 3) Encodes a real playable H.264 `.mp4` with Ken-Burns motion, crossfades & subtitles using
 *    Android's native hardware [Mp4VideoEncoder] (MediaCodec + MediaMuxer).
 * 4) Optionally routes to a free HuggingFace Space (Wan2.1/LTX-Video) or self-hosted ComfyUI server.
 */
object FreeVideoEngine {

    private const val TIMEOUT_MS = 25000

    suspend fun generate(
        context: Context,
        prompt: String,
        mode: VideoMode,
        durationMinutes: Int = 1,
        isTamil: Boolean = true,
        customEndpoint: String = "",
        bearerToken: String = "",
        aiBaseUrl: String = "",
        aiModel: String = "",
        aiApiKey: String = "",
        onProgress: (Float) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim().ifBlank { "cinematic golden hour ocean waves realistic 4k" }
        onProgress(0.05f)

        // 1. Optional remote real MP4 diffusion endpoint if user configured one
        if (mode == VideoMode.HF_SPACE_GRADIO && customEndpoint.isNotBlank()) {
            val mp4 = runCatching { tryHuggingFaceSpace(context, customEndpoint, bearerToken, cleanPrompt, onProgress) }.getOrNull()
            if (mp4 != null) return@withContext mp4
        } else if (mode == VideoMode.LOCAL_VIDEO_API && customEndpoint.isNotBlank()) {
            val mp4 = runCatching { tryLocalMp4Api(context, customEndpoint, bearerToken, cleanPrompt, onProgress) }.getOrNull()
            if (mp4 != null) return@withContext mp4
        }

        // 2. Built-in open-source Story -> Script -> Photorealistic Frames -> Native H.264 MP4!
        val minutes = durationMinutes.coerceIn(1, 10)
        val storyboard = StoryScriptPlanner.plan(
            topic = cleanPrompt,
            targetMinutes = minutes,
            isTamil = isTamil,
            customApiBaseUrl = aiBaseUrl,
            customModel = aiModel,
            customApiKey = aiApiKey
        )
        onProgress(0.15f)

        val outDir = File(context.cacheDir, "vera_story_${System.currentTimeMillis()}").apply { mkdirs() }
        // Download up to 12 unique photorealistic hero frames and reuse gracefully across long 10-min stories
        val uniqueCount = storyboard.scenes.size.coerceAtMost(12)
        val downloadedPaths = mutableListOf<String>()

        for (i in 0 until uniqueCount) {
            val shot = storyboard.scenes[i].visualPrompt
            runCatching {
                val encoded = URLEncoder.encode(shot, "UTF-8")
                val seed = (cleanPrompt.hashCode() and 0x7FFF) + i * 193
                val url = "https://image.pollinations.ai/prompt/$encoded?width=720&height=1280&nologo=true&enhance=true&seed=$seed"
                val bytes = httpGetBytes(url)
                if (bytes.size > 4096) {
                    val f = File(outDir, "scene_${i + 1}.jpg")
                    f.writeBytes(bytes)
                    downloadedPaths.add(f.absolutePath)
                }
            }
            onProgress(0.15f + ((i + 1).toFloat() / uniqueCount) * 0.4f)
        }

        val encodableScenes = storyboard.scenes.mapIndexed { idx, scene ->
            val imgPath = if (downloadedPaths.isNotEmpty()) downloadedPaths[idx % downloadedPaths.size] else null
            Mp4VideoEncoder.EncodableScene(
                imagePath = imgPath,
                narration = scene.narration,
                durationSec = scene.durationSec
            )
        }

        val mp4File = File(outDir, "vera_story_${minutes}m.mp4")
        val encodedOk = Mp4VideoEncoder.encodeToMp4(
            scenes = encodableScenes,
            outputFile = mp4File,
            onProgress = { p -> onProgress(0.55f + p * 0.45f) }
        )

        val combinedScript = storyboard.scenes.take(6).joinToString(" ") { it.narration }

        return@withContext when {
            encodedOk -> {
                onProgress(1f)
                GeneratedVideoResult.Mp4File(
                    localPath = mp4File.absolutePath,
                    prompt = cleanPrompt,
                    durationSec = storyboard.totalDurationSec,
                    narrationScript = combinedScript
                )
            }
            downloadedPaths.isNotEmpty() -> {
                onProgress(1f)
                GeneratedVideoResult.CinematicFrames(downloadedPaths, cleanPrompt)
            }
            else -> GeneratedVideoResult.Failed("Could not encode video on this device.")
        }
    }

    private fun tryHuggingFaceSpace(
        context: Context,
        baseUrl: String,
        token: String,
        prompt: String,
        onProgress: (Float) -> Unit
    ): GeneratedVideoResult.Mp4File? {
        val base = baseUrl.trim().trimEnd('/')
        val payload = JSONObject().put("data", JSONArray().put(prompt))
        val headers = mutableMapOf("Content-Type" to "application/json")
        if (token.isNotBlank()) headers["Authorization"] = "Bearer $token"

        val startResp = httpPost("$base/gradio_api/call/generate", headers, payload.toString())
        val eventId = JSONObject(startResp).optString("event_id")
        if (eventId.isBlank()) return null
        onProgress(0.35f)

        val streamUrl = "$base/gradio_api/call/generate/$eventId"
        val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = 90000
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
        }
        val body = try {
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        onProgress(0.8f)
        val mp4Url = Regex("https?://[^\"'\\s]+\\.mp4[^\"'\\s]*").find(body)?.value ?: return null
        val bytes = httpGetBytes(mp4Url)
        val out = File(context.cacheDir, "vera_hf_${System.currentTimeMillis()}.mp4")
        out.writeBytes(bytes)
        onProgress(1f)
        return GeneratedVideoResult.Mp4File(out.absolutePath, prompt)
    }

    private fun tryLocalMp4Api(
        context: Context,
        baseUrl: String,
        token: String,
        prompt: String,
        onProgress: (Float) -> Unit
    ): GeneratedVideoResult.Mp4File? {
        val url = baseUrl.trim().trimEnd('/')
        val payload = JSONObject().put("prompt", prompt)
        val headers = mutableMapOf("Content-Type" to "application/json")
        if (token.isNotBlank()) headers["Authorization"] = "Bearer $token"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = 90000
            doOutput = true
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.bufferedWriter().use { it.write(payload.toString()) }
            onProgress(0.55f)
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size < 4096) return null
            val out = File(context.cacheDir, "vera_local_${System.currentTimeMillis()}.mp4")
            out.writeBytes(bytes)
            onProgress(1f)
            GeneratedVideoResult.Mp4File(out.absolutePath, prompt)
        } finally {
            conn.disconnect()
        }
    }

    fun buildShotPrompts(userPrompt: String): List<String> = listOf(
        "wide establishing photorealistic cinematic film still, $userPrompt, dramatic lighting, 35mm lens, shallow depth of field, ultra realistic",
        "medium tracking shot photorealistic movie frame, $userPrompt, volumetric atmosphere, natural skin and texture detail, 8k film look",
        "intimate close-up cinematic still, $userPrompt, golden rim light, soft bokeh, realistic motion atmosphere",
        "sweeping aerial finale cinematic shot, $userPrompt, breathtaking composition, ultra detailed photorealism"
    )

    fun saveVideoOrFrameToGallery(context: Context, path: String, isMp4: Boolean): Boolean = runCatching {
        val src = File(path)
        if (!src.exists()) return false
        val name = if (isMp4) "Vera_Story_${System.currentTimeMillis()}.mp4" else "Vera_${System.currentTimeMillis()}.jpg"
        val mime = if (isMp4) "video/mp4" else "image/jpeg"
        val collection = if (isMp4) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val relPath = if (isMp4) Environment.DIRECTORY_MOVIES + "/Vera" else Environment.DIRECTORY_PICTURES + "/Vera"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
            }
        }
        val uri = context.contentResolver.insert(collection, values) ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            if (isMp4) {
                src.inputStream().use { it.copyTo(out) }
            } else {
                val bmp = BitmapFactory.decodeFile(path) ?: return false
                bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
        }
        true
    }.getOrDefault(false)

    private fun httpGetBytes(urlString: String): ByteArray {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = 40000
            setRequestProperty("User-Agent", "VeraOpen/3.1")
        }
        return try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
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
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
