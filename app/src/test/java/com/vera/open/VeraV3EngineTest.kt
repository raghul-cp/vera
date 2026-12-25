package com.vera.open

import com.vera.open.data.ai.LocalIntentEngine
import com.vera.open.data.ai.VeraCommand
import com.vera.open.data.creator.CreatorGrowthEngine
import com.vera.open.data.links.InspectedLink
import com.vera.open.data.links.LinkKind
import com.vera.open.data.links.LinkWorkflowEngine
import com.vera.open.data.local.DemoSeedData
import com.vera.open.data.trading.MarketSignalEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VeraV3EngineTest {

    private val snapshot = DemoSeedData.defaultSnapshot()

    @Test
    fun parsesMultiStepVoiceCommand() {
        val resp = LocalIntentEngine.process(
            prompt = "Turn on flashlight and open YouTube",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        assertTrue(resp.commands.any { it is VeraCommand.SetFlashlight && it.enabled })
        assertTrue(resp.commands.any { it is VeraCommand.OpenApp && it.appKey == "youtube" })
    }

    @Test
    fun voiceApprovalParsesTamilAndEnglishYesNo() {
        assertTrue(LocalIntentEngine.isApprovalYes("ஆமா பண்ணு"))
        assertTrue(LocalIntentEngine.isApprovalYes("yes boss go ahead"))
        assertTrue(LocalIntentEngine.isApprovalNo("வேண்டாம் கேன்சல்"))
        assertTrue(LocalIntentEngine.isApprovalNo("no cancel"))
        assertFalse(LocalIntentEngine.isApprovalYes("maybe later"))
    }

    @Test
    fun unlockDoorRequiresVoiceApproval() {
        val resp = LocalIntentEngine.process(
            prompt = "Unlock front door",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        assertTrue(resp.requiresVoiceApproval)
        assertTrue(resp.approvalQuestion.isNotBlank())
    }

    @Test
    fun extractsAndClassifiesLinks() {
        val ytUrl = LinkWorkflowEngine.extractFirstUrl("Check this https://youtu.be/abc123 today!")
        assertEquals("https://youtu.be/abc123", ytUrl)
        assertEquals(LinkKind.YOUTUBE, LinkWorkflowEngine.classify(ytUrl!!))
        assertEquals(LinkKind.INSTAGRAM, LinkWorkflowEngine.classify("https://www.instagram.com/reel/XYZ/"))
        assertEquals(LinkKind.GITHUB, LinkWorkflowEngine.classify("https://github.com/raghul-cp/vera"))
    }

    @Test
    fun creatorGrowthEngineAuditsLowViewYouTubeTitle() {
        val link = InspectedLink(
            url = "https://youtu.be/xyz",
            kind = LinkKind.YOUTUBE,
            title = "Vlog"
        )
        val audit = CreatorGrowthEngine.auditLink(link)
        assertTrue(audit.score < 70)
        assertTrue(audit.issues.isNotEmpty())
        assertTrue(audit.toTamilSpokenReport().contains("பாஸ்"))
    }

    @Test
    fun marketSignalEngineComputesIndicators() {
        val closes = List(60) { i -> 100.0 + i * 0.8 + (i % 3) * 0.5 }
        val signal = MarketSignalEngine.computeIndicators("NIFTYBEES.NS", closes)
        assertNotNull(signal)
        assertEquals("NIFTYBEES.NS", signal.symbol)
        assertTrue(signal.rsi14 > 50.0)
        assertTrue(signal.ma20 > signal.ma50)
        assertTrue(signal.toSpokenSummary().contains("Boss"))
    }

    @Test
    fun extractsOpenGraphMetaTags() {
        val html = """<html><head><meta property="og:title" content="Test Creator Reel"/></head></html>"""
        assertEquals("Test Creator Reel", LinkWorkflowEngine.extractMeta(html, "og:title"))
    }
}
