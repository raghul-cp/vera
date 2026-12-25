package com.vera.open

import com.vera.open.data.video.FreeVideoEngine
import com.vera.open.voice.VoiceprintVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VoiceprintAndVideoTest {

    private fun synthVoiceTone(fundamentalHz: Double, harmonic2Hz: Double, samplesCount: Int = 8000): ShortArray {
        val sr = VoiceprintVerifier.SAMPLE_RATE.toDouble()
        return ShortArray(samplesCount) { i ->
            val t = i / sr
            val sig = 0.45 * sin(2.0 * PI * fundamentalHz * t) + 0.25 * sin(2.0 * PI * harmonic2Hz * t)
            (sig * 16000).toInt().toShort()
        }
    }

    @Test
    fun identicalSpeakerSignalProducesHighSimilarity() {
        val a = synthVoiceTone(145.0, 290.0)
        val b = synthVoiceTone(148.0, 296.0)
        val va = VoiceprintVerifier.extractSpeakerVector(a)
        val vb = VoiceprintVerifier.extractSpeakerVector(b)
        assertNotNull(va)
        assertNotNull(vb)
        val sim = VoiceprintVerifier.cosineSimilarity(va!!, vb!!)
        assertTrue("Expected high similarity for same speaker, got $sim", sim > 0.85f)
    }

    @Test
    fun differentSpeakerFrequencyProducesLowerSimilarity() {
        val owner = synthVoiceTone(125.0, 250.0)
        val other = synthVoiceTone(410.0, 1230.0)
        val vo = VoiceprintVerifier.extractSpeakerVector(owner)!!
        val vx = VoiceprintVerifier.extractSpeakerVector(other)!!
        val sim = VoiceprintVerifier.cosineSimilarity(vo, vx)
        assertTrue("Expected lower similarity for distinct voice profile, got $sim", sim < 0.78f)
    }

    @Test
    fun videoEngineBuildsFourCinematicShotPrompts() {
        val shots = FreeVideoEngine.buildShotPrompts("rain in Madurai temple street")
        assertEquals(4, shots.size)
        assertTrue(shots.all { it.contains("Madurai") })
    }
}
