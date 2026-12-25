package com.vera.open.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vera.open.data.trading.MarketSignal

fun growthScoreOf(signal: MarketSignal): Int {
    var score = 50
    if (signal.price > signal.ma20) score += 16 else score -= 12
    if (signal.ma20 > signal.ma50) score += 16 else score -= 10
    if (signal.macd >= signal.macdSignal) score += 12 else score -= 8
    score += when {
        signal.rsi14 in 45.0..68.0 -> 10
        signal.rsi14 in 30.0..44.9 -> 6 // healthy pullback watch
        signal.rsi14 > 75.0 -> -15 // overbought caution
        else -> -4
    }
    return score.coerceIn(10, 96)
}

@Composable
fun StockAnalyzerPanel(
    signals: List<MarketSignal>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onSpeakSummary: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.TrendingUp, null, tint = Color(0xFF38BDF8))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Stock & ETF Growth Analyzer", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text("Live MA20 · MA50 · RSI-14 · MACD", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB4BC))
                }
            }
            Row {
                IconButton(onClick = {
                    val top = signals.maxByOrNull { growthScoreOf(it) }
                    if (top != null) {
                        val score = growthScoreOf(top)
                        onSpeakSummary("பாஸ், இப்போ ஸ்ட்ராங் குரோத் ஸ்கோர்ல இருக்கறது ${top.symbol}. ஸ்கோர் நூத்துக்கு $score, விலை ${"%.1f".format(top.price)}, RSI ${"%.0f".format(top.rsi14)}. டிரெண்ட் ${top.bias} — இது கல்விக்கான டெக்னிக்கல் அனாலிசிஸ் மட்டும்தான், இன்வெஸ்ட் பண்ணும் முன் ரிஸ்க் செக் பண்ணுங்க.")
                    }
                }) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color(0xFFFFB733))
                }
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    if (isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Rounded.Refresh, null, tint = Color.White)
                }
            }
        }

        if (signals.isEmpty() && !isLoading) {
            Text(
                "Tap refresh to pull live NIFTY, ETF & US stock signals.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9FB4BC)
            )
        } else {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(signals.sortedByDescending { growthScoreOf(it) }, key = { it.symbol }) { sig ->
                    val score = growthScoreOf(sig)
                    val accent = when {
                        score >= 72 -> Color(0xFF42F5D7)
                        score >= 52 -> Color(0xFFFFB733)
                        else -> Color(0xFFFF6B6B)
                    }
                    Surface(
                        color = Color(0xFF0E1D24),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(sig.symbol, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("%.2f".format(sig.price), style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { score / 100f },
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Score $score/100 · RSI ${"%.0f".format(sig.rsi14)}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFB7CCD3))
                                Text(sig.bias.uppercase(), style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        Text(
            "Educational technical signals only — not guaranteed returns or licensed financial advice.",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF7D959E)
        )
        Spacer(Modifier.height(12.dp))
    }
}
