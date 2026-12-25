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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
 * Pure text-free "ChatGPT Sky" fluid liquid-cloud Voice Orb with subtle Stark halo precision.
 * Soft drifting atmospheric plasma clouds swirl organically inside a luminous glass sphere,
 * rippling smoothly with real microphone RMS amplitude and fluent speaking cadence.
 */
@Composable
fun JarvisOrb(
    state: OrbState,
    audioLevel: Float,
    progress: Float = 0f,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "vera_sky_orb")

    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(
                when (state) {
                    OrbState.SPEAKING -> 3200
                    OrbState.THINKING, OrbState.GENERATING_VIDEO -> 2400
                    OrbState.LISTENING -> 3800
                    else -> 8200
                },
                easing = LinearEasing
            )
        ),
        label = "cloud_drift"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(26000, easing = LinearEasing)),
        label = "halo_spin"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (state == OrbState.SPEAKING || state == OrbState.AWAITING_APPROVAL) 420 else 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val ripple by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "ripple"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 320f),
        label = "smooth_level"
    )

    // Luminous ChatGPT Sky palette blended with adaptive Stark mood states
    val skyDeep by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> Color(0xFF0284C7)
            OrbState.CALIBRATING -> Color(0xFF2563EB)
            OrbState.LISTENING -> Color(0xFF0096FF)
            OrbState.THINKING -> Color(0xFFD97706)
            OrbState.AWAITING_APPROVAL -> Color(0xFFEA580C)
            OrbState.SPEAKING -> Color(0xFF0EA5E9)
            OrbState.REJECTED -> Color(0xFFDC2626)
            OrbState.GENERATING_VIDEO -> Color(0xFF7C3AED)
        },
        animationSpec = tween(380),
        label = "sky_deep"
    )
    val skyMid by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> Color(0xFF38BDF8)
            OrbState.CALIBRATING -> Color(0xFF60A5FA)
            OrbState.LISTENING -> Color(0xFF38E8FF)
            OrbState.THINKING -> Color(0xFFFBBF24)
            OrbState.AWAITING_APPROVAL -> Color(0xFFFBBF24)
            OrbState.SPEAKING -> Color(0xFF67E8F9)
            OrbState.REJECTED -> Color(0xFFF87171)
            OrbState.GENERATING_VIDEO -> Color(0xFFA855F7)
        },
        animationSpec = tween(380),
        label = "sky_mid"
    )
    val skyCloud by animateColorAsState(
        targetValue = when (state) {
            OrbState.IDLE -> Color(0xFFE0F2FE)
            OrbState.CALIBRATING -> Color(0xFFDBEAFE)
            OrbState.LISTENING -> Color(0xFFFFFFFF)
            OrbState.THINKING -> Color(0xFFFEF3C7)
            OrbState.AWAITING_APPROVAL -> Color(0xFFFFEDD5)
            OrbState.SPEAKING -> Color(0xFFFFFFFF)
            OrbState.REJECTED -> Color(0xFFFECACA)
            OrbState.GENERATING_VIDEO -> Color(0xFFEDE9FE)
        },
        animationSpec = tween(380),
        label = "sky_cloud"
    )

    val interaction = remember { MutableInteractionSource() }

    Canvas(
        modifier = modifier
            .size(340.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onTap)
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)

        val energy = when (state) {
            OrbState.SPEAKING -> 0.48f + smoothLevel * 0.52f + breathe * 0.22f
            OrbState.LISTENING, OrbState.CALIBRATING -> 0.22f + smoothLevel * 0.85f
            OrbState.AWAITING_APPROVAL -> 0.4f + breathe * 0.35f
            OrbState.THINKING, OrbState.GENERATING_VIDEO -> 0.38f + breathe * 0.28f
            OrbState.REJECTED -> 0.6f
            OrbState.IDLE -> breathe * 0.14f
        }

        val sphereR = size.minDimension * (0.31f + energy * 0.045f)

        // 1. Soft wide celestial sky bloom halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    skyMid.copy(alpha = 0.42f + energy * 0.18f),
                    skyDeep.copy(alpha = 0.18f + energy * 0.1f),
                    Color.Transparent
                ),
                center = center,
                radius = size.minDimension * (0.5f + energy * 0.05f)
            ),
            radius = size.minDimension * 0.52f,
            center = center
        )

        // 2. Silky expanding aurora ripples while listening, speaking, or awaiting voice approval
        if (state == OrbState.LISTENING || state == OrbState.SPEAKING || state == OrbState.AWAITING_APPROVAL) {
            for (i in 0 until 2) {
                val p = (ripple + i * 0.5f) % 1f
                drawCircle(
                    color = skyCloud.copy(alpha = (1f - p) * 0.35f),
                    radius = sphereR * (1.02f + p * 0.44f),
                    center = center,
                    style = Stroke(width = 3f)
                )
            }
        }

        // 3. Subtle orbiting micro-arc glass halo (minimal futuristic precision)
        rotate(spin, pivot = center) {
            val arcR = sphereR * 1.18f
            val topLeft = Offset(cx - arcR, cy - arcR)
            val arcSize = Size(arcR * 2f, arcR * 2f)
            drawArc(
                color = skyCloud.copy(alpha = 0.28f),
                startAngle = 15f,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
            )
            drawArc(
                color = skyMid.copy(alpha = 0.36f),
                startAngle = 195f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
            )
        }

        // 4. Circular progress ring during calibration or 10-min MP4 video encoding
        if (state == OrbState.GENERATING_VIDEO || state == OrbState.CALIBRATING) {
            val progR = sphereR * 1.28f
            drawArc(
                color = skyCloud.copy(alpha = 0.94f),
                startAngle = -90f,
                sweepAngle = progress.coerceIn(0.05f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(cx - progR, cy - progR),
                size = Size(progR * 2f, progR * 2f),
                style = Stroke(width = 6.5f, cap = StrokeCap.Round)
            )
        }

        // 5. Organic breathing spherical boundary (ChatGPT Sky fluid silhouette!)
        val blobPath = Path()
        val steps = 64
        for (i in 0..steps) {
            val angle = (i.toFloat() / steps) * 2f * PI.toFloat()
            val wobble = when (state) {
                OrbState.SPEAKING -> (sin(angle * 3f + drift * 2f) * 0.045f + cos(angle * 5f - drift * 1.5f) * 0.03f) * (0.4f + smoothLevel * 0.9f)
                OrbState.LISTENING -> (sin(angle * 4f + drift * 1.8f) * 0.04f) * (0.35f + smoothLevel)
                OrbState.THINKING, OrbState.GENERATING_VIDEO -> sin(angle * 2f + drift * 2f) * 0.03f
                else -> sin(angle * 2f + drift) * 0.014f
            }
            val r = sphereR * (1f + wobble)
            val x = cx + cos(angle) * r
            val y = cy + sin(angle) * r
            if (i == 0) blobPath.moveTo(x, y) else blobPath.lineTo(x, y)
        }
        blobPath.close()

        // Base sky ocean sphere
        drawPath(
            path = blobPath,
            brush = Brush.verticalGradient(
                colors = listOf(skyCloud.copy(alpha = 0.95f), skyMid, skyDeep),
                startY = cy - sphereR,
                endY = cy + sphereR
            )
        )

        // Internal swirling liquid-sky clouds clipped smoothly inside the orb!
        clipPath(blobPath) {
            val c1 = Offset(
                cx + cos(drift) * sphereR * 0.36f,
                cy + sin(drift * 1.2f) * sphereR * 0.28f - sphereR * 0.14f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(skyCloud.copy(alpha = 0.85f), skyMid.copy(alpha = 0.28f), Color.Transparent),
                    center = c1,
                    radius = sphereR * 0.78f
                ),
                radius = sphereR * 0.8f,
                center = c1
            )

            val c2 = Offset(
                cx + cos(-drift * 0.9f + 2.1f) * sphereR * 0.4f,
                cy + sin(drift * 0.8f + 1.4f) * sphereR * 0.34f + sphereR * 0.12f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.65f + energy * 0.25f), skyDeep.copy(alpha = 0.1f), Color.Transparent),
                    center = c2,
                    radius = sphereR * 0.72f
                ),
                radius = sphereR * 0.74f,
                center = c2
            )

            val c3 = Offset(
                cx + sin(drift * 1.4f + 4.0f) * sphereR * 0.3f,
                cy + cos(drift * 1.1f + 3.2f) * sphereR * 0.3f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(skyDeep.copy(alpha = 0.55f), Color.Transparent),
                    center = c3,
                    radius = sphereR * 0.65f
                ),
                radius = sphereR * 0.66f,
                center = c3
            )

            // Soft horizon specular highlight (gives glassy Sky-orb depth)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx - sphereR * 0.26f, cy - sphereR * 0.32f),
                    radius = sphereR * 0.52f
                ),
                radius = sphereR * 0.54f,
                center = Offset(cx - sphereR * 0.26f, cy - sphereR * 0.32f)
            )
        }

        // Crisp subtle rim glow
        drawPath(
            path = blobPath,
            color = Color.White.copy(alpha = 0.38f + energy * 0.22f),
            style = Stroke(width = 2.4f)
        )
    }
}
