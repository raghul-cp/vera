package com.vera.open.data.trading

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.max

data class MarketSignal(
    val symbol: String,
    val price: Double,
    val ma20: Double,
    val ma50: Double,
    val rsi14: Double,
    val macd: Double,
    val macdSignal: Double,
    val bias: String
) {
    fun toSpokenSummary(): String {
        val priceText = "%.2f".format(price)
        val rsiText = "%.0f".format(rsi14)
        return "Boss, $symbol is trading at $priceText. R S I is $rsiText, and moving averages signal a $bias stance."
    }
}

/**
 * Real-time ETF / Stock signal analyzer ported in pure Kotlin from raghul-cp/trading-ai-agent.
 * Uses Yahoo Finance's public chart endpoint (no API key required) to compute MA20, MA50, RSI-14, and MACD.
 */
object MarketSignalEngine {

    suspend fun analyze(rawSymbol: String): MarketSignal? = withContext(Dispatchers.IO) {
        val symbol = normalizeSymbol(rawSymbol)
        runCatching {
            val encoded = URLEncoder.encode(symbol, "UTF-8")
            val url = "https://query1.finance.yahoo.com/v8/finance/chart/$encoded?range=6mo&interval=1d"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 8000
                setRequestProperty("User-Agent", "VeraOpen/3.0")
            }
            val body = try {
                if (conn.responseCode !in 200..299) return@runCatching null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            parseAndCompute(symbol, body)
        }.getOrNull()
    }

    fun normalizeSymbol(raw: String): String {
        val clean = raw.trim().uppercase()
        return when {
            clean.contains("RELIANCE") -> "RELIANCE.NS"
            clean.contains("TCS") -> "TCS.NS"
            clean.contains("INFY") || clean.contains("INFOSYS") -> "INFY.NS"
            clean.contains("HDFC") -> "HDFCBANK.NS"
            clean.contains("NIFTY") && clean.contains("BEES") -> "NIFTYBEES.NS"
            clean.contains("GOLD") && clean.contains("BEES") -> "GOLDBEES.NS"
            clean.contains("NIFTY") -> "^NSEI"
            clean.contains("APPLE") || clean == "AAPL" -> "AAPL"
            clean.contains("TESLA") || clean == "TSLA" -> "TSLA"
            clean.contains("NVIDIA") || clean == "NVDA" -> "NVDA"
            clean.contains("SPY") -> "SPY"
            clean.contains("QQQ") -> "QQQ"
            clean.contains("BTC") || clean.contains("BITCOIN") -> "BTC-USD"
            else -> clean.replace(Regex("[^A-Z0-9.^\\-]"), "").ifBlank { "NIFTYBEES.NS" }
        }
    }

    fun parseAndCompute(symbol: String, jsonRaw: String): MarketSignal? {
        val root = JSONObject(jsonRaw)
        val resultArr = root.optJSONObject("chart")?.optJSONArray("result") ?: return null
        val first = resultArr.optJSONObject(0) ?: return null
        val quote = first.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0) ?: return null
        val closeArr = quote.optJSONArray("close") ?: return null
        val closes = mutableListOf<Double>()
        for (i in 0 until closeArr.length()) {
            if (!closeArr.isNull(i)) {
                val v = closeArr.optDouble(i)
                if (v.isFinite() && v > 0.0) closes.add(v)
            }
        }
        if (closes.size < 25) return null
        return computeIndicators(symbol, closes)
    }

    fun computeIndicators(symbol: String, closes: List<Double>): MarketSignal {
        val price = closes.last()
        val ma20 = closes.takeLast(20).average()
        val ma50 = closes.takeLast(minOf(50, closes.size)).average()
        val rsi14 = computeRsi(closes, 14)
        val macdSeries = computeMacdSeries(closes)
        val macd = macdSeries.last()
        val signal = ema(macdSeries, 9).last()

        val bias = when {
            price > ma20 && ma20 >= ma50 && rsi14 in 42.0..72.0 && macd >= signal -> "bullish buy"
            rsi14 > 75.0 -> "overbought caution"
            rsi14 < 30.0 -> "oversold bounce watch"
            price < ma20 && macd < signal -> "bearish defensive"
            else -> "neutral hold"
        }
        return MarketSignal(symbol, price, ma20, ma50, rsi14, macd, signal, bias)
    }

    private fun computeRsi(closes: List<Double>, period: Int): Double {
        if (closes.size <= period) return 50.0
        var gainSum = 0.0
        var lossSum = 0.0
        val start = max(1, closes.size - period)
        for (i in start until closes.size) {
            val delta = closes[i] - closes[i - 1]
            if (delta > 0) gainSum += delta else lossSum += -delta
        }
        val avgGain = gainSum / period
        val avgLoss = lossSum / period
        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    private fun computeMacdSeries(closes: List<Double>): List<Double> {
        val e12 = ema(closes, 12)
        val e26 = ema(closes, 26)
        return List(closes.size) { i -> e12[i] - e26[i] }
    }

    private fun ema(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val k = 2.0 / (period + 1.0)
        val out = MutableList(values.size) { values[0] }
        for (i in 1 until values.size) {
            out[i] = values[i] * k + out[i - 1] * (1.0 - k)
        }
        return out
    }
}
