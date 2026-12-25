package com.vera.open.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class OwnerVoiceprint(
    val vector: List<Float>,
    val sampleCount: Int = 1,
    val enrolledAtMs: Long = 0L
)

/**
 * Lightweight on-device speaker verification engine.
 * Extracts a normalized 24-band log-mel-inspired spectral fingerprint plus
 * pitch/zero-crossing characteristics directly from 16kHz PCM audio.
 *
 * Note: Privacy-first acoustic gate running 100% locally (no cloud upload).
 * Designed behind clean vector similarity so an ONNX ECAPA-TDNN model can
 * be plugged in later without changing callers.
 */
class VoiceprintVerifier(context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val storeFile = File(context.filesDir, "owner_voiceprint_v1.json")

    @Volatile
    private var cachedPrint: OwnerVoiceprint? = load()

    val isEnrolled: Boolean
        get() = cachedPrint != null && cachedPrint!!.vector.size == FEATURE_DIM

    fun clearEnrollment() {
        cachedPrint = null
        runCatching { if (storeFile.exists()) storeFile.delete() }
    }

    /**
     * Records a short PCM sample on a background thread and saves/refines the owner voiceprint.
     * Returns true if clear speech audio was captured and enrolled.
     */
    @SuppressLint("MissingPermission")
    suspend fun enrollFromMicrophone(
        durationMs: Long = 3200L,
        onLevel: (Float) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        val samples = recordPcm(durationMs, onLevel) ?: return@withContext false
        val feature = extractSpeakerVector(samples) ?: return@withContext false
        val existing = cachedPrint
        val merged = if (existing != null && existing.vector.size == FEATURE_DIM) {
            val weight = existing.sampleCount.toFloat()
            val combined = FloatArray(FEATURE_DIM) { i ->
                (existing.vector[i] * weight + feature[i]) / (weight + 1f)
            }
            normalize(combined).toList()
        } else {
            feature.toList()
        }
        val vp = OwnerVoiceprint(
            vector = merged,
            sampleCount = (existing?.sampleCount ?: 0) + 1,
            enrolledAtMs = System.currentTimeMillis()
        )
        cachedPrint = vp
        runCatching { storeFile.writeText(json.encodeToString(vp)) }
        true
    }

    /**
     * Checks whether raw PCM audio matches the enrolled owner voiceprint.
     * Returns cosine similarity in [0, 1], or 1.0f when no voiceprint is enrolled yet.
     */
    fun verifySamples(samples: ShortArray): Float {
        val enrolled = cachedPrint ?: return 1.0f
        if (enrolled.vector.size != FEATURE_DIM) return 1.0f
        val candidate = extractSpeakerVector(samples) ?: return 0f
        return cosineSimilarity(enrolled.vector.toFloatArray(), candidate)
    }

    @SuppressLint("MissingPermission")
    suspend fun captureAndVerify(
        durationMs: Long = 1100L,
        threshold: Float = DEFAULT_THRESHOLD,
        onLevel: (Float) -> Unit = {}
    ): Pair<Boolean, Float> = withContext(Dispatchers.IO) {
        if (!isEnrolled) return@withContext true to 1.0f
        val samples = recordPcm(durationMs, onLevel) ?: return@withContext false to 0f
        val score = verifySamples(samples)
        (score >= threshold) to score
    }

    @SuppressLint("MissingPermission")
    private fun recordPcm(durationMs: Long, onLevel: (Float) -> Unit): ShortArray? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAME_SIZE * 2)

        val totalSamples = ((SAMPLE_RATE * durationMs) / 1000L).toInt()
        val out = ShortArray(totalSamples)
        var recorder: AudioRecord? = null
        return try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) return null
            recorder.startRecording()
            var offset = 0
            val chunk = ShortArray(FRAME_SIZE)
            while (offset < totalSamples) {
                val read = recorder.read(chunk, 0, minOf(chunk.size, totalSamples - offset))
                if (read <= 0) break
                System.arraycopy(chunk, 0, out, offset, read)
                offset += read
                var sumSq = 0.0
                for (i in 0 until read) {
                    val v = chunk[i] / 32768.0
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / read).toFloat()
                onLevel((rms * 5.5f).coerceIn(0f, 1f))
            }
            if (offset < SAMPLE_RATE / 3) null else out.copyOf(offset)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
    }

    private fun load(): OwnerVoiceprint? = runCatching {
        if (storeFile.exists()) json.decodeFromString<OwnerVoiceprint>(storeFile.readText()) else null
    }.getOrNull()

    companion object {
        const val SAMPLE_RATE = 16000
        const val FRAME_SIZE = 512
        const val BAND_COUNT = 22
        const val FEATURE_DIM = BAND_COUNT + 2 // 22 log-energy spectral bands + ZCR mean + spectral centroid
        const val DEFAULT_THRESHOLD = 0.82f

        /**
         * Pure-Kotlin speaker feature extractor (testable on JVM without Android framework).
         */
        fun extractSpeakerVector(samples: ShortArray): FloatArray? {
            if (samples.size < FRAME_SIZE) return null
            val bandEnergies = DoubleArray(BAND_COUNT)
            var voicedFrames = 0
            var zcrSum = 0.0
            var centroidSum = 0.0

            // Log-spaced center frequencies from 85 Hz (male fundamental) to 4600 Hz (formants)
            val bandFreqs = DoubleArray(BAND_COUNT) { idx ->
                85.0 * Math.pow(4600.0 / 85.0, idx.toDouble() / (BAND_COUNT - 1).coerceAtLeast(1))
            }

            var start = 0
            while (start + FRAME_SIZE <= samples.size) {
                var sumSq = 0.0
                var zcr = 0
                val frame = DoubleArray(FRAME_SIZE)
                for (i in 0 until FRAME_SIZE) {
                    val v = samples[start + i] / 32768.0
                    // Hann window
                    val w = 0.5 * (1.0 - cos((2.0 * PI * i) / (FRAME_SIZE - 1)))
                    frame[i] = v * w
                    sumSq += v * v
                    if (i > 0 && ((samples[start + i] >= 0) != (samples[start + i - 1] >= 0))) {
                        zcr++
                    }
                }
                val rms = sqrt(sumSq / FRAME_SIZE)
                if (rms > 0.012) {
                    voicedFrames++
                    zcrSum += zcr.toDouble() / FRAME_SIZE
                    var weightedFreq = 0.0
                    var magTotal = 1e-9
                    for (b in 0 until BAND_COUNT) {
                        val freq = bandFreqs[b]
                        val omega = (2.0 * PI * freq) / SAMPLE_RATE
                        var re = 0.0
                        var im = 0.0
                        // Goertzel-equivalent sparse DFT bin evaluation (fast on mobile CPU)
                        var n = 0
                        while (n < FRAME_SIZE) {
                            val angle = omega * n
                            re += frame[n] * cos(angle)
                            im -= frame[n] * sin(angle)
                            n += 2
                        }
                        val mag = sqrt(re * re + im * im)
                        bandEnergies[b] += ln(1.0 + mag)
                        weightedFreq += freq * mag
                        magTotal += mag
                    }
                    centroidSum += (weightedFreq / magTotal) / 4600.0
                }
                start += FRAME_SIZE / 2
            }

            if (voicedFrames < 2) return null
            val raw = FloatArray(FEATURE_DIM)
            var meanBand = 0.0
            for (b in 0 until BAND_COUNT) {
                val avg = bandEnergies[b] / voicedFrames
                raw[b] = avg.toFloat()
                meanBand += avg
            }
            meanBand /= BAND_COUNT
            // Cepstral-like mean subtraction removes microphone volume differences
            for (b in 0 until BAND_COUNT) {
                raw[b] = (raw[b] - meanBand.toFloat())
            }
            raw[BAND_COUNT] = ((zcrSum / voicedFrames) * 4.0).toFloat()
            raw[BAND_COUNT + 1] = ((centroidSum / voicedFrames) * 2.0).toFloat()
            return normalize(raw)
        }

        fun normalize(vec: FloatArray): FloatArray {
            var sumSq = 0.0
            for (v in vec) sumSq += v * v
            val norm = sqrt(sumSq).toFloat().coerceAtLeast(1e-6f)
            return FloatArray(vec.size) { i -> vec[i] / norm }
        }

        fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
            if (a.size != b.size || a.isEmpty()) return 0f
            var dot = 0.0
            var na = 0.0
            var nb = 0.0
            for (i in a.indices) {
                dot += a[i] * b[i]
                na += a[i] * a[i]
                nb += b[i] * b[i]
            }
            val denom = sqrt(na * nb).coerceAtLeast(1e-9)
            return (dot / denom).toFloat().coerceIn(0f, 1f)
        }
    }
}
