package com.vera.open

import com.vera.open.data.ai.LocalIntentEngine
import com.vera.open.data.ai.VeraCommand
import com.vera.open.data.local.DemoSeedData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalIntentEngineTest {

    private val snapshot = DemoSeedData.defaultSnapshot()

    @Test
    fun parsesEnglishLightOffCommand() {
        val result = LocalIntentEngine.process(
            prompt = "Turn off office lights",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val cmd = result.commands.filterIsInstance<VeraCommand.ToggleDevice>().single()
        assertEquals("dev_light_office", cmd.deviceId)
        assertEquals(false, cmd.turnOn)
    }

    @Test
    fun parsesTamilLightOffCommand() {
        val result = LocalIntentEngine.process(
            prompt = "விளக்கு off",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val cmd = result.commands.filterIsInstance<VeraCommand.ToggleDevice>().first()
        assertEquals(false, cmd.turnOn)
    }

    @Test
    fun parsesThermostatTemperatureSetpoint() {
        val result = LocalIntentEngine.process(
            prompt = "Set AC to 21.5 degrees",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val tempCmd = result.commands.filterIsInstance<VeraCommand.SetThermostat>().single()
        assertEquals(21.5f, tempCmd.targetTemp, 0.01f)
    }

    @Test
    fun parsesClosingLockdownSceneAndArmsSecurity() {
        val result = LocalIntentEngine.process(
            prompt = "Run closing lockdown now",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        assertTrue(result.commands.any { it is VeraCommand.RunScene && it.sceneId == "scene_closing_lock" })
        assertTrue(result.commands.any { it is VeraCommand.ArmSecurity })
    }

    @Test
    fun parsesRealisticVideoGenerationCommand() {
        val result = LocalIntentEngine.process(
            prompt = "Generate a realistic cinematic video of rain in Chennai at night",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val vidCmd = result.commands.filterIsInstance<VeraCommand.GenerateVideo>().single()
        assertTrue(vidCmd.prompt.contains("Chennai", ignoreCase = true))
    }

    @Test
    fun parsesTamilVideoGenerationCommand() {
        val result = LocalIntentEngine.process(
            prompt = "ocean sunset realistic வீடியோ உருவாக்கு",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val vidCmd = result.commands.filterIsInstance<VeraCommand.GenerateVideo>().single()
        assertTrue(vidCmd.prompt.contains("ocean", ignoreCase = true))
    }

    @Test
    fun parsesPhoneFlashlightAndAppCommands() {
        val torch = LocalIntentEngine.process("Turn on flashlight", snapshot.devices, snapshot.scenes, snapshot.reviews, snapshot.profile.name)
        assertEquals(true, torch.commands.filterIsInstance<VeraCommand.SetFlashlight>().single().enabled)

        val yt = LocalIntentEngine.process("Play lo-fi beats on YouTube", snapshot.devices, snapshot.scenes, snapshot.reviews, snapshot.profile.name)
        assertTrue(yt.commands.filterIsInstance<VeraCommand.SearchYouTube>().single().query.contains("lo-fi", ignoreCase = true))
    }

    @Test
    fun reviewSummaryStaysConciseForVoice() {
        val result = LocalIntentEngine.process(
            prompt = "Show pending reviews",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        assertTrue(result.replyText.contains("pending reviews"))
        assertTrue(result.commands.isEmpty())
    }
}
