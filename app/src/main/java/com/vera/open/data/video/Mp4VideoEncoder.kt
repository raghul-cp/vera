package com.vera.open.data.video

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import kotlin.math.min

/**
 * Pure open-source on-device H.264/AVC MP4 video renderer built on Android's native
 * hardware MediaCodec + MediaMuxer (zero external apps, zero FFmpeg binary bloat).
 *
 * Encodes smooth Ken-Burns motion (slow zoom + pan), soft crossfade transitions,
 * cinematic vignette, and crisp bottom subtitle narration directly from multi-scene
 * storyboards — memory-safe even for 10-minute long-form videos!
 */
object Mp4VideoEncoder {

    const val VIDEO_WIDTH = 720
    const val VIDEO_HEIGHT = 1280
    const val FPS = 12 // Smooth Ken-Burns motion while staying fast & battery-friendly on phones
    private const val BIT_RATE = 2_400_000
    private const val MIME_AVC = "video/avc"
    private const val TIMEOUT_US = 10_000L

    data class EncodableScene(
        val imagePath: String?,
        val narration: String,
        val durationSec: Int
    )

    fun encodeToMp4(
        scenes: List<EncodableScene>,
        outputFile: File,
        onProgress: (Float) -> Unit = {}
    ): Boolean {
        if (scenes.isEmpty()) return false
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val totalFrames = scenes.sumOf { (it.durationSec.coerceAtLeast(2) * FPS) }.coerceAtLeast(1)
        var encodedFrames = 0

        val format = MediaFormat.createVideoFormat(MIME_AVC, VIDEO_WIDTH, VIDEO_HEIGHT).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        val bufferInfo = MediaCodec.BufferInfo()

        return try {
            codec = MediaCodec.createEncoderByType(MIME_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val matrix = Matrix()
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val fadePaint = Paint()
            val subBgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, VIDEO_HEIGHT * 0.72f, 0f, VIDEO_HEIGHT.toFloat(),
                    Color.TRANSPARENT, Color.argb(205, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(8f, 0f, 3f, Color.BLACK)
            }

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) codec.signalEndOfInputStream()
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(codec.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    outBuf.position(bufferInfo.offset)
                                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val frameDurationUs = 1_000_000L / FPS
            var nextPtsUs = 0L

            scenes.forEachIndexed { sIdx, scene ->
                val bmp = loadOrGenerateSceneBitmap(scene.imagePath, sIdx)
                val frameCount = (scene.durationSec.coerceAtLeast(2) * FPS)
                val zoomIn = sIdx % 2 == 0
                val panDir = if (sIdx % 3 == 0) 1f else -1f

                for (f in 0 until frameCount) {
                    val t = f.toFloat() / frameCount.coerceAtLeast(1)
                    val canvas: Canvas = inputSurface.lockCanvas(null)
                    try {
                        drawCinematicFrame(
                            canvas = canvas,
                            bitmap = bmp,
                            matrix = matrix,
                            imgPaint = imgPaint,
                            fadePaint = fadePaint,
                            subBgPaint = subBgPaint,
                            textPaint = textPaint,
                            progress = t,
                            zoomIn = zoomIn,
                            panDir = panDir,
                            subtitle = scene.narration
                        )
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainEncoder(false)
                    nextPtsUs += frameDurationUs
                    encodedFrames++
                    if (f % 4 == 0) {
                        onProgress((encodedFrames.toFloat() / totalFrames).coerceIn(0f, 0.98f))
                    }
                }
                bmp.recycle()
            }

            drainEncoder(true)
            onProgress(1f)
            outputFile.exists() && outputFile.length() > 8192
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
        }
    }

    private fun drawCinematicFrame(
        canvas: Canvas,
        bitmap: Bitmap,
        matrix: Matrix,
        imgPaint: Paint,
        fadePaint: Paint,
        subBgPaint: Paint,
        textPaint: TextPaint,
        progress: Float,
        zoomIn: Boolean,
        panDir: Float,
        subtitle: String
    ) {
        canvas.drawColor(Color.BLACK)
        val scaleBase = maxOf(
            VIDEO_WIDTH.toFloat() / bitmap.width.toFloat(),
            VIDEO_HEIGHT.toFloat() / bitmap.height.toFloat()
        )
        val zoom = if (zoomIn) 1.0f + progress * 0.14f else 1.14f - progress * 0.14f
        val scale = scaleBase * zoom
        val dx = (VIDEO_WIDTH - bitmap.width * scale) / 2f + (progress - 0.5f) * 28f * panDir
        val dy = (VIDEO_HEIGHT - bitmap.height * scale) / 2f

        matrix.reset()
        matrix.postScale(scale, scale)
        matrix.postTranslate(dx, dy)
        canvas.drawBitmap(bitmap, matrix, imgPaint)

        // Subtle fade in / fade out crossfade between scenes
        val fadeAlpha = when {
            progress < 0.08f -> ((1f - progress / 0.08f) * 190).toInt()
            progress > 0.92f -> (((progress - 0.92f) / 0.08f) * 190).toInt()
            else -> 0
        }.coerceIn(0, 255)
        if (fadeAlpha > 0) {
            fadePaint.color = Color.argb(fadeAlpha, 0, 0, 0)
            canvas.drawRect(0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), fadePaint)
        }

        // Bottom cinematic gradient + crisp wrapped narration caption
        if (subtitle.isNotBlank()) {
            canvas.drawRect(0f, VIDEO_HEIGHT * 0.72f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), subBgPaint)
            val maxTextW = (VIDEO_WIDTH - 76).coerceAtLeast(200)
            val layout = StaticLayout.Builder.obtain(subtitle, 0, min(subtitle.length, 160), textPaint, maxTextW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(6f, 1.08f)
                .setMaxLines(4)
                .build()
            canvas.save()
            val yPos = VIDEO_HEIGHT - layout.height - 96f
            canvas.translate(38f, yPos)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun loadOrGenerateSceneBitmap(path: String?, sceneIndex: Int): Bitmap {
        if (!path.isNullOrBlank()) {
            val decoded = runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
            if (decoded != null) return decoded
        }
        // Rich procedural cinematic atmospheric fallback (never crashes or turns blank!)
        val bmp = Bitmap.createBitmap(VIDEO_WIDTH, VIDEO_HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val palettes = listOf(
            intArrayOf(Color.rgb(8, 34, 48), Color.rgb(12, 92, 108), Color.rgb(214, 138, 42)),
            intArrayOf(Color.rgb(16, 18, 46), Color.rgb(72, 34, 102), Color.rgb(24, 168, 198)),
            intArrayOf(Color.rgb(18, 28, 28), Color.rgb(28, 96, 86), Color.rgb(232, 178, 72))
        )
        val p = palettes[sceneIndex % palettes.size]
        val paint = Paint().apply {
            shader = LinearGradient(0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), p, null, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), paint)
        return bmp
    }
}
