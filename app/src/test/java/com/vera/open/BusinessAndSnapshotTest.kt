package com.vera.open

import com.vera.open.data.local.DemoSeedData
import com.vera.open.data.model.VeraSnapshot
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessAndSnapshotTest {

    @Test
    fun aiSearchScoreReflectsCompletedChecklistPoints() {
        val profile = DemoSeedData.defaultProfile()
        // Default: 20 + 20 + 15 = 55 out of 100
        assertEquals(55, profile.aiSearchScore)

        val allDone = profile.copy(checks = profile.checks.map { it.copy(completed = true) })
        assertEquals(100, allDone.aiSearchScore)
    }

    @Test
    fun snapshotRoundTripsThroughJsonSerialization() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = DemoSeedData.defaultSnapshot()
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<VeraSnapshot>(encoded)

        assertEquals(original.devices.size, decoded.devices.size)
        assertEquals(original.scenes.size, decoded.scenes.size)
        assertEquals(original.reviews.size, decoded.reviews.size)
        assertEquals(original.profile.name, decoded.profile.name)
        assertTrue(decoded.settings.ownerVoiceOnly)
        assertTrue(decoded.settings.autoListenLoop)
        assertTrue(decoded.settings.hapticsEnabled)
    }
}
