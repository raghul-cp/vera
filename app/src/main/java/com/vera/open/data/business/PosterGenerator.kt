package com.vera.open.data.business

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GeneratedPoster(
    val localPath: String,
    val title: String,
    val offerBadge: String,
    val caption: String
)

/**
 * Real on-device 1080x1350 Instagram/WhatsApp Business Poster Generator.
 * Fetches a free photorealistic background (with rich luxury dark-gold fallback),
 * composites brand typography, offer badge, store name, and CTA via native Canvas,
 * and saves a sharp PNG directly to the device Gallery (Pictures/Vera).
 */
object PosterGenerator {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    suspend fun generate(
        context: Context,
        businessName: String,
        title: String,
        offerBadge: String,
        caption: String,
        contactPhone: String
    ): GeneratedPoster = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifBlank { "Grand Weekend Sale" }
        val cleanBadge = offerBadge.trim().ifBlank { "SPECIAL OFFER" }
        val bgBitmap = runCatching { fetchBackground(cleanTitle) }.getOrNull()

        val poster = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(poster)

        // 1. Background (photorealistic AI image OR luxury Stark emerald-gold gradient)
        if (bgBitmap != null) {
            val scale = maxOf(WIDTH.toFloat() / bgBitmap.width, HEIGHT.toFloat() / bgBitmap.height)
            val sw = bgBitmap.width * scale
            val sh = bgBitmap.height * scale
            val left = (WIDTH - sw) / 2f
            val top = (HEIGHT - sh) / 2f
            canvas.drawBitmap(bgBitmap, null, RectF(left, top, left + sw, top + sh), Paint(Paint.FILTER_BITMAP_FLAG))
            bgBitmap.recycle()
        } else {
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
                    intArrayOf(Color.rgb(6, 32, 38), Color.rgb(10, 74, 72), Color.rgb(18, 22, 28)),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)
        }

        // 2. Dark editorial overlay for ultra-crisp text contrast
        val overlay = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                intArrayOf(Color.argb(145, 2, 10, 14), Color.argb(95, 2, 10, 14), Color.argb(235, 2, 8, 12)),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), overlay)

        // 3. Subtle gold inner border frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.argb(160, 255, 194, 70)
        }
        canvas.drawRoundRect(RectF(48f, 48f, WIDTH - 48f, HEIGHT - 48f), 42f, 42f, framePaint)

        // 4. Store Brand Name (top)
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 206, 102)
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val brandLayout = StaticLayout.Builder.obtain(businessName.uppercase(), 0, businessName.length, brandPaint, WIDTH - 140)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate(70f, 108f)
        brandLayout.draw(canvas)
        canvas.restore()

        // 5. Offer Badge Pill (center-upper)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 183, 51) }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 16, 20)
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val badgeW = (badgeTextPaint.measureText(cleanBadge) + 120f).coerceIn(360f, WIDTH - 180f)
        val badgeRect = RectF((WIDTH - badgeW) / 2f, 520f, (WIDTH + badgeW) / 2f, 640f)
        canvas.drawRoundRect(badgeRect, 60f, 60f, badgePaint)
        canvas.drawText(cleanBadge, WIDTH / 2f, 600f, badgeTextPaint)

        // 6. Main Headline Title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 86f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(14f, 0f, 6f, Color.BLACK)
        }
        val titleLayout = StaticLayout.Builder.obtain(cleanTitle, 0, cleanTitle.length, titlePaint, WIDTH - 150)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(8f, 1.05f)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(75f, 700f)
        titleLayout.draw(canvas)
        canvas.restore()

        // 7. Caption / Supporting line
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(215, 232, 236)
            textSize = 38f
        }
        val subText = caption.trim().ifBlank { "Visit us today or message on WhatsApp for instant pickup!" }.take(150)
        val subLayout = StaticLayout.Builder.obtain(subText, 0, subText.length, subPaint, WIDTH - 170)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.1f)
            .setMaxLines(3)
            .build()
        canvas.save()
        canvas.translate(85f, 995f)
        subLayout.draw(canvas)
        canvas.restore()

        // 8. Footer Contact / CTA Bar
        val ctaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(25, 211, 243) }
        val ctaTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(2, 12, 16)
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val ctaRect = RectF(160f, 1175f, WIDTH - 160f, 1265f)
        canvas.drawRoundRect(ctaRect, 45f, 45f, ctaPaint)
        canvas.drawText(contactPhone.ifBlank { "ORDER ON WHATSAPP" }, WIDTH / 2f, 1234f, ctaTextPaint)

        // Save to cache & Gallery
        val outFile = File(context.cacheDir, "vera_poster_${System.currentTimeMillis()}.png")
        outFile.outputStream().use { poster.compress(Bitmap.CompressFormat.PNG, 95, it) }
        savePosterToGallery(context, poster)
        poster.recycle()

        GeneratedPoster(
            localPath = outFile.absolutePath,
            title = cleanTitle,
            offerBadge = cleanBadge,
            caption = subText
        )
    }

    private fun fetchBackground(topic: String): Bitmap? {
        val prompt = URLEncoder.encode("luxury minimal commercial photography background for $topic, warm lighting, bokeh, no text, ultra realistic", "UTF-8")
        val url = "https://image.pollinations.ai/prompt/$prompt?width=720&height=900&nologo=true&enhance=true"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = 18000
            setRequestProperty("User-Agent", "VeraOpen/3.2")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size < 4096) null else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } finally {
            conn.disconnect()
        }
    }

    private fun savePosterToGallery(context: Context, bmp: Bitmap) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "Vera_Poster_${System.currentTimeMillis()}.png")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Vera")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        }
    }
}
