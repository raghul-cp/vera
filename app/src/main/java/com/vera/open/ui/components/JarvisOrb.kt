package com.vera.open.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbState {
    IDLE,
    CALIBRATING,
    LISTENING,
    THINKING,
    SPEAKING,
    REJECTED,
    GENERATING_VIDEO
}

/**
 * Pure text-free holographic Jarvis-style voice orb reacting live to microphone RMS,
 * TTS speaking syllable cadence, speaker verification state, and video generation progress.
 */
@Composable
fun JarvisOrb(
    state: OrbState,
    audioLevel: Float,
    progress: Float = 0f,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "jarvis_orb")

    val slowSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing)),
        label = "slow_spin"
    )
    val fastSpin by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            tween(if (state == OrbState.THINKING || state == OrbState.GENERATING_VIDEO) 2600 else 9500, easing = LinearEasing)
        ),
        label = "fast_spin"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (state == OrbState.SPEAKING) 380 else 2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(if (state == OrbState.SPEAKING) 720 else 1900, easing = LinearEasing)
        ),
        label = "wave_phase"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 360f),
        label = "smooth_level"
    )

    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> Color(0xFF00DFC2)
            OrbState.CALIBRATING -> Color(0xFF38BDF8)
            OrbState.LISTENING -> Color(0xFF22F5FF)
            OrbState.THINKING -> Color(0xFFF6B93B)
            OrbState.SPEAKING -> Color(0xFF4CF7D5)
            OrbState.REJECTED -> Color(0xFFFF5A52)
            OrbState.GENERATING_VIDEO -> Color(0xFFA855F7)
        },
        animationSpec = tween(320),
        label = "orb_primary"
    )
    val accentColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> Color(0xFF0284C7)
            OrbState.CALIBRATING -> Color(0xFF818CF8)
            OrbState.LISTENING -> Color(0xFF06B6D4)
            OrbState.THINKING -> Color(0xFFFF8C42)
            OrbState.SPEAKING -> Color(0xFFFFD166)
            OrbState.REJECTED -> Color(0xFFDC2626)
            OrbState.GENERATING_VIDEO -> Color(0xFF22D3EE)
        },
        animationSpec = tween(320),
        label = "orb_accent"
    )

    val interaction = remember { MutableInteractionSource() }

    Canvas(
        modifier = modifier
            .size(310.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onTap)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val baseR = size.minDimension * 0.24f

        val energy = when (state) {
            OrbState.SPEAKING -> 0.45f + smoothLevel * 0.55f + breathe * 0.22f
            OrbState.LISTENING, OrbState.CALIBRATING -> 0.22f + smoothLevel * 0.9f
            OrbState.THINKING, OrbState.GENERATING_VIDEO -> 0.4f + breathe * 0.35f
            OrbState.REJECTED -> 0.65f
            OrbState.IDLE -> breathe * 0.18f
        }

        // 1. Ambient outer nebula halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.28f + energy * 0.2f),
                    accentColor.copy(alpha = 0.1f + energy * 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = size.minDimension * (0.48f + energy * 0.08f)
            ),
            radius = size.minDimension * 0.52f,
            center = center
        )

        // 2. Outer segmented Jarvis arc ring
        rotate(slowSpin, pivot = center) {
            val arcR = baseR * 1.92f
            val arcSize = Size(arcR * 2f, arcR * 2f)
            val topLeft = Offset(cx - arcR, cy - arcR)
            val segments = 6
            for (i in 0 until segments) {
                drawArc(
                    color = primaryColor.copy(alpha = if (i % 2 == 0) 0.42f else 0.16f),
                    startAngle = i * (360f / segments) + 8f,
                    sweepAngle = (360f / segments) - 24f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }
        }

        // 3. Secondary counter-rotating precision ring
        rotate(fastSpin, pivot = center) {
            val ringR = baseR * 1.62f
            val ringSize = Size(ringR * 2f, ringR * 2f)
            val topLeft = Offset(cx - ringR, cy - ringR)
            val count = 3
            for (i in 0 until count) {
                drawArc(
                    color = accentColor.copy(alpha = 0.55f),
                    startAngle = i * 120f + 10f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = ringSize,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
        }

        // 4. Video generation circular progress ring (icon-free feedback)
        if (state == OrbState.GENERATING_VIDEO || state == OrbState.CALIBRATING) {
            val progR = baseR * 2.08f
            drawArc(
                color = accentColor.copy(alpha = 0.92f),
                startAngle = -90f,
                sweepAngle = (progress.coerceIn(0.05f, 1f)) * 360f,
                useCenter = false,
                topLeft = Offset(cx - progR, cy - progR),
                size = Size(progR * 2f, progR * 2f),
                style = Stroke(width = 7f, cap = StrokeCap.Round)
            )
        }

        // 5. 44-bar organic radial waveform equalizer (vibrates with voice RMS & speaking cadence!)
        val barCount = 44
        val innerWaveR = baseR * 1.24f
        for (i in 0 until barCount) {
            val angleRad = (i * 2.0 * PI) / barCount
            val harmonic = (
                sin(angleRad * 4 + wavePhase) * 0.5 +
                    sin(angleRad * 7 - wavePhase * 1.6) * 0.35 +
                    sin(angleRad * 2 + wavePhase * 0.8) * 0.15
                ).toFloat()
            val normalizedHarmonic = (harmonic + 1f) * 0.5f
            val amp = when (state) {
                OrbState.SPEAKING -> 10f + normalizedHarmonic * (34f + smoothLevel * 44f)
                OrbState.LISTENING, OrbState.CALIBRATING -> 8f + normalizedHarmonic * (18f + smoothLevel * 54f)
                OrbState.THINKING, OrbState.GENERATING_VIDEO -> 10f + normalizedHarmonic * 24f
                OrbState.REJECTED -> 18f + (if (i % 2 == 0) 18f else 4f)
                OrbState.IDLE -> 4f + normalizedHarmonic * 10f
            }
            val start = Offset(
                cx + (cos(angleRad) * innerWaveR).toFloat(),
                cy + (sin(angleRad) * innerWaveR).toFloat()
            )
            val end = Offset(
                cx + (cos(angleRad) * (innerWaveR + amp)).toFloat(),
                cy + (sin(angleRad) * (innerWaveR + amp)).toFloat()
            )
            val color = if (i % 3 == 0) accentColor else primaryColor
            drawLine(
                color = color.copy(alpha = 0.55f + normalizedHarmonic * 0.4f),
                start = start,
                end = end,
                strokeWidth = 4.2f,
                cap = StrokeCap.Round
            )
        }

        // 6. Luminous concentric plasma core
        val coreR = baseR * (0.94f + energy * 0.16f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    primaryColor.copy(alpha = 0.88f),
                    accentColor.copy(alpha = 0.48f),
                    Color(0xFF02060A).copy(alpha = 0.15f)
                ),
                center = center,
                radius = coreR
            ),
            radius = coreR,
            center = center
        )

        // Inner crisp tech aperture rings
        drawCircle(
            color = Color.White.copy(alpha = 0.65f),
            radius = coreR * 0.56f,
            center = center,
            style = Stroke(width = 2.5f)
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.75f),
            radius = coreR * 0.3f,
            center = center,
            style = Stroke(width = 3.5f)
        )
    }
}
