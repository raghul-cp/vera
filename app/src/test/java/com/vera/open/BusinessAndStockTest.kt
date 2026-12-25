package com.vera.open

import com.vera.open.data.ai.LocalIntentEngine
import com.vera.open.data.ai.VeraCommand
import com.vera.open.data.local.DemoSeedData
import com.vera.open.data.trading.MarketSignal
import com.vera.open.ui.components.growthScoreOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessAndStockTest {

    private val snapshot = DemoSeedData.defaultSnapshot()

    @Test
    fun parsesTamilPosterVoiceCommand() {
        val res = LocalIntentEngine.process(
            prompt = "25% offer Diwali போஸ்டர் ரெடி பண்ணு",
            devices = snapshot.devices,
            scenes = snapshot.scenes,
            reviews = snapshot.reviews,
            businessName = snapshot.profile.name
        )
        val cmd = res.commands.filterIsInstance<VeraCommand.GeneratePoster>().single()
        assertEquals("25% OFF", cmd.badge)
        assertTrue(cmd.title.contains("Diwali", ignoreCase = true))
    }

    @Test
    fun growthScoreRanksStrongUptrendHigherThanDowntrend() {
        val bullish = MarketSignal("NIFTYBEES.NS", 280.0, 270.0, 260.0, 58.0, 2.4, 1.5, "bullish buy")
        val bearish = MarketSignal("XYZ.NS", 90.0, 100.0, 110.0, 28.0, -2.0, -0.5, "bearish defensive")
        val bullScore = growthScoreOf(bullish)
        val bearScore = growthScoreOf(bearish)
        assertTrue("Expected bullScore ($bullScore) >= 75", bullScore >= 75)
        assertTrue("Expected bearScore ($bearScore) <= 40", bearScore <= 40)
    }
}
