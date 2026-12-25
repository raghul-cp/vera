package com.vera.open

import com.vera.open.data.ai.LocalIntentEngine
import com.vera.open.data.ai.VeraCommand
import com.vera.open.data.local.DemoSeedData
import com.vera.open.data.video.StoryScriptPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryVideoPipelineTest {

    private val snapshot = DemoSeedData.defaultSnapshot()

    @Test
    fun parsesTenMinuteTamilStoryVideoCommand() {
        val res = LocalIntentEngine.process(
            prompt = "10 மினிட்ஸ் ஸ்டோரி வீடியோ future city பற்றி உருவாக்கு",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val cmd = res.commands.filterIsInstance<VeraCommand.GenerateVideo>().single()
        assertEquals(10, cmd.durationMinutes)
        assertTrue(cmd.prompt.contains("future city", ignoreCase = true))
        assertTrue(res.replyText.contains("10"))
    }

    @Test
    fun parsesEnglishFiveMinuteScriptVideoCommand() {
        val res = LocalIntentEngine.process(
            prompt = "Create a 5 minute script video about space exploration",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val cmd = res.commands.filterIsInstance<VeraCommand.GenerateVideo>().single()
        assertEquals(5, cmd.durationMinutes)
        assertTrue(cmd.prompt.contains("space", ignoreCase = true))
    }

    @Test
    fun storyPlannerExpandsToFullTenMinutes() {
        val seed = StoryScriptPlanner.parseScenesJson(
            """[{"narration":"Intro scene.","visualPrompt":"wide aerial shot of Chennai coast"}]""",
            "Chennai coast"
        )
        assertEquals(1, seed.size)
        val expanded = StoryScriptPlanner.expandToTargetLength("Chennai coast", seed, 50, isTamil = true)
        assertEquals(50, expanded.size)
        val totalSec = expanded.sumOf { it.durationSec }
        assertEquals(600, totalSec) // Exact 10 minutes!
    }
}
