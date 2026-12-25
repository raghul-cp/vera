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
    FREE_CINEMATIC_FRAMES("Free AI Cinematic Reel"),
    HF_SPACE_GRADIO("HuggingFace Space (Wan/LTX)"),
    LOCAL_VIDEO_API("Local Server (ComfyUI/GPU)")
}

sealed interface GeneratedVideoResult {
    data class Mp4File(val localPath: String, val prompt: String) : GeneratedVideoResult
    data class CinematicFrames(val framePaths: List<String>, val prompt: String) : GeneratedVideoResult
    data class Failed(val reason: String) : GeneratedVideoResult
}

/**
 * Pluggable free realistic AI video generator:
 * 1) Free zero-key multi-shot photorealistic reel via Pollinations AI frames animated with
 *    smooth Ken-Burns camera motion + crossfades directly inside the Vera viewport.
 * 2) Optional free public HuggingFace Space (Gradio API: Wan2.1 / LTX-Video / CogVideoX).
 * 3) Optional self-hosted ComfyUI / LAN video endpoint returning real .mp4.
 */
object FreeVideoEngine {

    private const val TIMEOUT_MS = 25000

    suspend fun generate(
        context: Context,
        prompt: String,
        mode: VideoMode,
        customEndpoint: String = "",
        bearerToken: String = "",
        onProgress: (Float) -> Unit = {}
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim().ifBlank { "cinematic golden hour ocean waves realistic 4k" }
        onProgress(0.1f)

        // 1. Try real MP4 endpoint if configured
        if (mode == VideoMode.HF_SPACE_GRADIO && customEndpoint.isNotBlank()) {
            val mp4 = runCatching { tryHuggingFaceSpace(context, customEndpoint, bearerToken, cleanPrompt, onProgress) }.getOrNull()
            if (mp4 != null) return@withContext mp4
        } else if (mode == VideoMode.LOCAL_VIDEO_API && customEndpoint.isNotBlank()) {
            val mp4 = runCatching { tryLocalMp4Api(context, customEndpoint, bearerToken, cleanPrompt, onProgress) }.getOrNull()
            if (mp4 != null) return@withContext mp4
        }

        // 2. Zero-key free photorealistic multi-shot cinematic reel fallback/default
        generateFreeCinematicReel(context, cleanPrompt, onProgress)
    }

    private fun generateFreeCinematicReel(
        context: Context,
        prompt: String,
        onProgress: (Float) -> Unit
    ): GeneratedVideoResult {
        val shotPrompts = buildShotPrompts(prompt)
        val outDir = File(context.cacheDir, "vera_video_${System.currentTimeMillis()}").apply { mkdirs() }
        val paths = mutableListOf<String>()

        shotPrompts.forEachIndexed { idx, shot ->
            runCatching {
                val encoded = URLEncoder.encode(shot, "UTF-8")
                val seed = (prompt.hashCode() and 0x7FFF) + idx * 137
                val url = "https://image.pollinations.ai/prompt/$encoded?width=720&height=1280&nologo=true&enhance=true&seed=$seed"
                val bytes = httpGetBytes(url)
                if (bytes.size > 4096) {
                    val file = File(outDir, "frame_${idx + 1}.jpg")
                    file.writeBytes(bytes)
                    paths.add(file.absolutePath)
                }
            }
            onProgress(0.15f + ((idx + 1).toFloat() / shotPrompts.size) * 0.8f)
        }

        return if (paths.isNotEmpty()) {
            onProgress(1f)
            GeneratedVideoResult.CinematicFrames(paths, prompt)
        } else {
            GeneratedVideoResult.Failed("Network unavailable for free video frames")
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
        val name = if (isMp4) "Vera_${System.currentTimeMillis()}.mp4" else "Vera_${System.currentTimeMillis()}.jpg"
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
            setRequestProperty("User-Agent", "VeraOpen/2.0")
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
