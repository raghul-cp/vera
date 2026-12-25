package com.vera.open.ui.components

import android.graphics.BitmapFactory
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vera.open.data.video.GeneratedVideoResult
import kotlinx.coroutines.delay

/**
 * Full-screen, zero-text player for both real AI .mp4 videos and free
 * photorealistic Ken-Burns cinematic reels.
 */
@Composable
fun CinematicVideoPlayer(
    video: GeneratedVideoResult,
    onSave: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (video) {
            is GeneratedVideoResult.Mp4File -> {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val vv = this
                            setVideoPath(video.localPath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                            setMediaController(MediaController(ctx).apply { setAnchorView(vv) })
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            is GeneratedVideoResult.CinematicFrames -> {
                var frameIndex by remember(video.framePaths) { mutableIntStateOf(0) }
                LaunchedEffect(video.framePaths) {
                    while (video.framePaths.isNotEmpty()) {
                        delay(3400L)
                        frameIndex = (frameIndex + 1) % video.framePaths.size
                    }
                }
                val motion = rememberInfiniteTransition(label = "ken_burns")
                val scale by motion.animateFloat(
                    initialValue = 1.02f,
                    targetValue = 1.15f,
                    animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Reverse),
                    label = "kb_scale"
                )
                val panX by motion.animateFloat(
                    initialValue = -18f,
                    targetValue = 18f,
                    animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
                    label = "kb_pan"
                )

                Crossfade(
                    targetState = frameIndex,
                    animationSpec = tween(900),
                    label = "reel_crossfade"
                ) { idx ->
                    val path = video.framePaths.getOrNull(idx)
                    val bmp = remember(path) { path?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() } }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = panX
                                }
                        )
                    }
                }
            }

            is GeneratedVideoResult.Failed -> Unit
        }

        // Icon-only floating top controls (zero text clutter)
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = onSave,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, tint = Color.White)
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White)
            }
        }
    }
}
