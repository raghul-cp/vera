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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
    AWAITING_APPROVAL,
    SPEAKING,
    REJECTED,
    GENERATING_VIDEO
}

/**
 * Pure text-free holographic Tony Stark JARVIS Arc-Reactor voice orb.
 * Features 60-tick precision outer compass bezel, counter-rotating Stark energy arcs,
 * expanding sonar shockwaves, 48-bar audio-reactive waveform equalizer, and geometric
 * triangle reactor core responding live to voice RMS and fluent speaking cadence.
 */
@Composable
fun JarvisOrb(
    state: OrbState,
    audioLevel: Float,
    progress: Float = 0f,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "stark_arc")

    val slowSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing)),
        label = "slow_spin"
    )
    val fastSpin by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            tween(
                when (state) {
                    OrbState.THINKING, OrbState.GENERATING_VIDEO -> 2100
                    OrbState.AWAITING_APPROVAL -> 3400
                    OrbState.SPEAKING -> 4800
                    else -> 11000
                },
                easing = LinearEasing
            )
        ),
        label = "fast_spin"
    )
    val sonar by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1700, easing = LinearEasing)),
        label = "sonar"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (state == OrbState.SPEAKING || state == OrbState.AWAITING_APPROVAL) 340 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(if (state == OrbState.SPEAKING) 640 else 1850, easing = LinearEasing)
        ),
        label = "wave_phase"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 420f),
        label = "smooth_level"
    )

    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> Color(0xFF19D3F3)
            OrbState.CALIBRATING -> Color(0xFF38BDF8)
            OrbState.LISTENING -> Color(0xFF36F9FF)
            OrbState.THINKING -> Color(0xFFFFB733)
            OrbState.AWAITING_APPROVAL -> Color(0xFFFFC845)
            OrbState.SPEAKING -> Color(0xFF42F5D7)
            OrbState.REJECTED -> Color(0xFFFF5252)
            OrbState.GENERATING_VIDEO -> Color(0xFFA855F7)
        },
        animationSpec = tween(260),
        label = "orb_primary"
    )
    val accentColor by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> Color(0xFFFFB733)
            OrbState.CALIBRATING -> Color(0xFF818CF8)
            OrbState.LISTENING -> Color(0xFF0099FF)
            OrbState.THINKING -> Color(0xFFFF7A18)
            OrbState.AWAITING_APPROVAL -> Color(0xFFFF6B00)
            OrbState.SPEAKING -> Color(0xFFFFCA55)
            OrbState.REJECTED -> Color(0xFFDC2626)
            OrbState.GENERATING_VIDEO -> Color(0xFF22D3EE)
        },
        animationSpec = tween(260),
        label = "orb_accent"
    )

    val interaction = remember { MutableInteractionSource() }

    Canvas(
        modifier = modifier
            .size(336.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onTap)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val baseR = size.minDimension * 0.23f

        val energy = when (state) {
            OrbState.SPEAKING -> 0.52f + smoothLevel * 0.58f + breathe * 0.25f
            OrbState.LISTENING, OrbState.CALIBRATING -> 0.26f + smoothLevel * 0.92f
            OrbState.AWAITING_APPROVAL -> 0.45f + breathe * 0.4f
            OrbState.THINKING, OrbState.GENERATING_VIDEO -> 0.42f + breathe * 0.35f
            OrbState.REJECTED -> 0.7f
            OrbState.IDLE -> breathe * 0.2f
        }

        // 1. Deep radial arc glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.34f + energy * 0.2f),
                    accentColor.copy(alpha = 0.14f + energy * 0.08f),
                    Color.Transparent
                ),
                center = center,
                radius = size.minDimension * (0.49f + energy * 0.06f)
            ),
            radius = size.minDimension * 0.52f,
            center = center
        )

        // 2. Expanding sonar shockwave rings while listening, speaking, or awaiting voice approval
        if (state == OrbState.LISTENING || state == OrbState.SPEAKING || state == OrbState.AWAITING_APPROVAL) {
            for (i in 0 until 2) {
                val p = (sonar + i * 0.5f) % 1f
                val shockR = baseR * (1.25f + p * 0.95f)
                drawCircle(
                    color = (if (i == 0) primaryColor else accentColor).copy(alpha = (1f - p) * 0.42f),
                    radius = shockR,
                    center = center,
                    style = Stroke(width = 3f)
                )
            }
        }

        // 3. Outer 60-tick precision Tony Stark HUD compass bezel
        rotate(slowSpin * 0.5f, pivot = center) {
            val tickOuter = baseR * 2.02f
            for (i in 0 until 60) {
                val major = i % 5 == 0
                val tickInner = if (major) baseR * 1.88f else baseR * 1.94f
                val rad = (i * 6.0 * PI) / 180.0
                val p1 = Offset(cx + (cos(rad) * tickInner).toFloat(), cy + (sin(rad) * tickInner).toFloat())
                val p2 = Offset(cx + (cos(rad) * tickOuter).toFloat(), cy + (sin(rad) * tickOuter).toFloat())
                drawLine(
                    color = (if (major) accentColor else primaryColor).copy(alpha = if (major) 0.65f else 0.25f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (major) 3.2f else 1.6f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 4. Outer segmented energy arcs
        rotate(slowSpin, pivot = center) {
            val arcR = baseR * 1.76f
            val arcSize = Size(arcR * 2f, arcR * 2f)
            val topLeft = Offset(cx - arcR, cy - arcR)
            for (i in 0 until 8) {
                drawArc(
                    color = primaryColor.copy(alpha = if (i % 2 == 0) 0.58f else 0.2f),
                    startAngle = i * 45f + 6f,
                    sweepAngle = 29f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }
        }

        // 5. Counter-rotating Stark reactor coil wedges
        rotate(fastSpin, pivot = center) {
            val ringR = baseR * 1.54f
            val ringSize = Size(ringR * 2f, ringR * 2f)
            val topLeft = Offset(cx - ringR, cy - ringR)
            for (i in 0 until 3) {
                drawArc(
                    color = accentColor.copy(alpha = 0.72f),
                    startAngle = i * 120f + 12f,
                    sweepAngle = 68f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = ringSize,
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
            }
        }

        // 6. Progress ring for calibration or realistic video generation
        if (state == OrbState.GENERATING_VIDEO || state == OrbState.CALIBRATING) {
            val progR = baseR * 2.13f
            drawArc(
                color = accentColor.copy(alpha = 0.95f),
                startAngle = -90f,
                sweepAngle = progress.coerceIn(0.05f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(cx - progR, cy - progR),
                size = Size(progR * 2f, progR * 2f),
                style = Stroke(width = 7f, cap = StrokeCap.Round)
            )
        }

        // 7. 48-bar vibrant organic radial audio equalizer
        val barCount = 48
        val innerWaveR = baseR * 1.15f
        for (i in 0 until barCount) {
            val angleRad = (i * 2.0 * PI) / barCount
            val harmonic = (
                sin(angleRad * 4 + wavePhase) * 0.5 +
                    sin(angleRad * 8 - wavePhase * 1.7) * 0.35 +
                    sin(angleRad * 2 + wavePhase * 0.9) * 0.15
                ).toFloat()
            val h = (harmonic + 1f) * 0.5f
            val amp = when (state) {
                OrbState.SPEAKING -> 12f + h * (38f + smoothLevel * 48f)
                OrbState.LISTENING, OrbState.CALIBRATING -> 9f + h * (20f + smoothLevel * 58f)
                OrbState.AWAITING_APPROVAL -> 12f + h * (24f + breathe * 22f)
                OrbState.THINKING, OrbState.GENERATING_VIDEO -> 10f + h * 26f
                OrbState.REJECTED -> 18f + (if (i % 2 == 0) 20f else 4f)
                OrbState.IDLE -> 5f + h * 11f
            }
            val start = Offset(
                cx + (cos(angleRad) * innerWaveR).toFloat(),
                cy + (sin(angleRad) * innerWaveR).toFloat()
            )
            val end = Offset(
                cx + (cos(angleRad) * (innerWaveR + amp)).toFloat(),
                cy + (sin(angleRad) * (innerWaveR + amp)).toFloat()
            )
            val color = if (i % 4 == 0) accentColor else primaryColor
            drawLine(
                color = color.copy(alpha = 0.58f + h * 0.42f),
                start = start,
                end = end,
                strokeWidth = 4.2f,
                cap = StrokeCap.Round
            )
        }

        // 8. Luminous plasma core sphere
        val coreR = baseR * (0.94f + energy * 0.15f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    primaryColor.copy(alpha = 0.92f),
                    accentColor.copy(alpha = 0.44f),
                    Color(0xFF010408).copy(alpha = 0.12f)
                ),
                center = center,
                radius = coreR
            ),
            radius = coreR,
            center = center
        )

        // 9. Iconic Stark triangular arc-reactor aperture inside the core
        val triR = coreR * 0.56f
        val triPath = Path().apply {
            for (k in 0..2) {
                val a = (k * 120.0 + 90.0) * PI / 180.0
                val x = cx + (cos(a) * triR).toFloat()
                val y = cy + (sin(a) * triR).toFloat()
                if (k == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(
            path = triPath,
            color = Color.White.copy(alpha = 0.72f),
            style = Stroke(width = 3.2f, join = StrokeJoin.Round)
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.9f),
            radius = coreR * 0.2f,
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = coreR * 0.11f,
            center = center
        )
    }
}
