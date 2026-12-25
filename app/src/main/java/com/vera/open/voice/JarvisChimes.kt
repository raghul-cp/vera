package com.vera.open.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-asset procedural PCM synthesizer for subtle, futuristic Jarvis-style audio cues.
 */
object JarvisChimes {

    private const val SAMPLE_RATE = 24000

    suspend fun playWake() = playSweep(startHz = 440.0, endHz = 880.0, durationMs = 150, volume = 0.22)

    suspend fun playComplete() = playChord(listOf(523.25, 659.25, 783.99), durationMs = 190, volume = 0.16)

    suspend fun playReject() = playSweep(startHz = 290.0, endHz = 165.0, durationMs = 180, volume = 0.18)

    private suspend fun playSweep(startHz: Double, endHz: Double, durationMs: Int, volume: Double) =
        withContext(Dispatchers.Default) {
            val count = (SAMPLE_RATE * durationMs) / 1000
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val freq = startHz + (endHz - startHz) * t
                val env = sin(PI * t) * exp(-1.2 * t)
                phase += (2.0 * PI * freq) / SAMPLE_RATE
                pcm[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt().toShort()
            }
            playPcm(pcm)
        }

    private suspend fun playChord(freqs: List<Double>, durationMs: Int, volume: Double) =
        withContext(Dispatchers.Default) {
            val count = (SAMPLE_RATE * durationMs) / 1000
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / count
                val env = sin(PI * t) * exp(-2.0 * t)
                var sample = 0.0
                for (f in freqs) {
                    sample += sin(2.0 * PI * f * i / SAMPLE_RATE)
                }
                pcm[i] = ((sample / freqs.size) * env * volume * Short.MAX_VALUE).toInt().toShort()
            }
            playPcm(pcm)
        }

    private fun playPcm(pcm: ShortArray) {
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / SAMPLE_RATE) + 40L)
            track.release()
        }
    }
}
