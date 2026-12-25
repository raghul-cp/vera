package com.vera.open.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.vera.open.data.model.AiProvider
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.ControllerMode
import com.vera.open.data.model.VideoProviderMode
import com.vera.open.ui.VeraVoiceUiState
import com.vera.open.ui.components.CinematicVideoPlayer
import com.vera.open.ui.components.JarvisOrb
import com.vera.open.ui.components.OrbState
import com.vera.open.voice.JarvisChimes
import com.vera.open.voice.JarvisHaptics
import com.vera.open.voice.VeraVoiceHelper
import com.vera.open.voice.VoiceprintVerifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure, text-free, full-screen Jarvis Voice Orb interface.
 * Zero words, zero cards, zero bottom nav bars on the main screen.
 * Automatically verifies the owner's voice, executes commands hands-free,
 * speaks fluent replies with tactile haptic resonance, and plays generated videos full-screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisOrbScreen(
    uiState: VeraVoiceUiState,
    onProcessCommand: (
        text: String,
        onSpokenReply: (String) -> Unit,
        onVideoStarted: () -> Unit,
        onVideoReady: () -> Unit,
        onVideoFailed: () -> Unit
    ) -> Unit,
    onOpenVideo: () -> Unit,
    onCloseVideo: () -> Unit,
    onSaveVideo: () -> Boolean,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectAiProvider: (AiProvider) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = uiState.snapshot.settings

    val voiceHelper = remember { VeraVoiceHelper(context) }
    val verifier = remember { VoiceprintVerifier(context) }
    val haptics = remember { JarvisHaptics(context) }

    var orbState by remember { mutableStateOf(OrbState.IDLE) }
    var audioLevel by remember { mutableFloatStateOf(0f) }
    var calibrationProgress by remember { mutableFloatStateOf(0f) }
    var isOwnerEnrolled by remember { mutableStateOf(verifier.isEnrolled) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    DisposableEffect(Unit) {
        onDispose { voiceHelper.release() }
    }

    lateinit var startHandsFreeCycle: () -> Unit

    fun speakWithHaptics(reply: String) {
        orbState = OrbState.SPEAKING
        voiceHelper.speakFluent(
            text = reply,
            languageTag = settings.voiceLanguageTag,
            pitch = settings.ttsPitch,
            rate = settings.ttsRate,
            onStart = {
                orbState = OrbState.SPEAKING
                if (settings.hapticsEnabled) haptics.pulseSpeakingSyllable(0.75f)
            },
            onPulse = { intensity ->
                audioLevel = intensity
                if (settings.hapticsEnabled) haptics.pulseSpeakingSyllable(intensity)
            },
            onDone = {
                audioLevel = 0f
                if (uiState.isGeneratingVideo) {
                    orbState = OrbState.GENERATING_VIDEO
                } else {
                    orbState = OrbState.IDLE
                    if (settings.autoListenLoop && !showSettingsSheet && !uiState.showVideoOverlay && hasMicPermission) {
                        scope.launch {
                            delay(420L)
                            if (orbState == OrbState.IDLE && !showSettingsSheet && !uiState.showVideoOverlay) {
                                startHandsFreeCycle()
                            }
                        }
                    }
                }
            }
        )
    }

    fun startSpeechRecognition() {
        orbState = OrbState.LISTENING
        voiceHelper.startListening(
            languageTag = settings.voiceLanguageTag,
            onRmsLevel = { audioLevel = it },
            onResult = { recognized ->
                orbState = OrbState.THINKING
                audioLevel = 0.25f
                if (settings.hapticsEnabled) haptics.pulseActionComplete()
                if (settings.chimesEnabled) scope.launch { JarvisChimes.playComplete() }

                onProcessCommand(
                    recognized,
                    { reply -> speakWithHaptics(reply) },
                    { orbState = OrbState.GENERATING_VIDEO },
                    {
                        if (settings.hapticsEnabled) haptics.pulseVideoReady()
                        if (settings.chimesEnabled) scope.launch { JarvisChimes.playComplete() }
                        orbState = OrbState.IDLE
                    },
                    {
                        if (settings.hapticsEnabled) haptics.pulseRejected()
                        speakWithHaptics("Video generation could not complete right now.")
                    }
                )
            },
            onError = { errCode ->
                audioLevel = 0f
                if (errCode == SpeechRecognizer.ERROR_NO_MATCH || errCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    orbState = OrbState.IDLE
                    if (settings.autoListenLoop && !showSettingsSheet && !uiState.showVideoOverlay && hasMicPermission) {
                        scope.launch {
                            delay(550L)
                            if (orbState == OrbState.IDLE && !showSettingsSheet && !uiState.showVideoOverlay) {
                                startHandsFreeCycle()
                            }
                        }
                    }
                } else {
                    orbState = OrbState.IDLE
                }
            }
        )
    }

    startHandsFreeCycle = {
        if (!hasMicPermission) {
            orbState = OrbState.IDLE
        } else {
            scope.launch {
                if (settings.chimesEnabled) JarvisChimes.playWake()
                if (settings.hapticsEnabled) haptics.pulseWake()

                // Optional owner-only acoustic voiceprint verification gate before accepting command
                if (settings.ownerVoiceOnly && verifier.isEnrolled) {
                    orbState = OrbState.LISTENING
                    val (matched, _) = verifier.captureAndVerify(
                        durationMs = 950L,
                        threshold = settings.voiceMatchThreshold,
                        onLevel = { lvl -> audioLevel = lvl }
                    )
                    if (!matched) {
                        audioLevel = 0f
                        orbState = OrbState.REJECTED
                        if (settings.hapticsEnabled) haptics.pulseRejected()
                        if (settings.chimesEnabled) JarvisChimes.playReject()
                        delay(700L)
                        orbState = OrbState.IDLE
                        if (settings.autoListenLoop && !showSettingsSheet && !uiState.showVideoOverlay) {
                            delay(350L)
                            startHandsFreeCycle()
                        }
                        return@launch
                    }
                }
                startSpeechRecognition()
            }
        }
    }

    fun enrollOwnerVoice() {
        if (!hasMicPermission) return
        showSettingsSheet = false
        orbState = OrbState.CALIBRATING
        calibrationProgress = 0.08f
        if (settings.chimesEnabled) scope.launch { JarvisChimes.playWake() }
        if (settings.hapticsEnabled) haptics.pulseWake()

        scope.launch {
            // Animate subtle progress arc while capturing 3.2s owner voiceprint
            val progJob = launch {
                var p = 0.08f
                while (p < 0.96f) {
                    delay(120L)
                    p = (p + 0.04f).coerceAtMost(0.96f)
                    calibrationProgress = p
                }
            }
            val ok = verifier.enrollFromMicrophone(
                durationMs = 3200L,
                onLevel = { audioLevel = it }
            )
            progJob.cancel()
            audioLevel = 0f
            calibrationProgress = 1f
            isOwnerEnrolled = verifier.isEnrolled
            if (ok) {
                if (settings.hapticsEnabled) haptics.pulseActionComplete()
                if (settings.chimesEnabled) JarvisChimes.playComplete()
                speakWithHaptics("Voiceprint locked. I will only respond to your voice.")
            } else {
                orbState = OrbState.REJECTED
                if (settings.hapticsEnabled) haptics.pulseRejected()
                delay(700L)
                orbState = OrbState.IDLE
            }
        }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasMicPermission = granted
        if (granted) startHandsFreeCycle()
    }

    // Gentle continuous rhythmic pulse while speaking so the orb stays fluent even on devices without onRangeStart
    LaunchedEffect(orbState) {
        if (orbState == OrbState.SPEAKING) {
            var tick = 0
            while (orbState == OrbState.SPEAKING) {
                tick++
                val wave = 0.45f + ((tick % 5) * 0.11f)
                audioLevel = wave
                if (settings.hapticsEnabled && tick % 2 == 0) {
                    haptics.pulseSpeakingSyllable(wave)
                }
                delay(150L)
            }
        }
    }

    // Auto-start hands-free listening immediately when app opens
    LaunchedEffect(hasMicPermission) {
        if (!hasMicPermission) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            delay(450L)
            if (orbState == OrbState.IDLE && settings.autoListenLoop && !uiState.showVideoOverlay) {
                startHandsFreeCycle()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF06161C), Color(0xFF02070B), Color(0xFF010305))
                )
            )
    ) {
        // CENTER: Pure holographic Jarvis Voice Orb — ZERO TEXT!
        JarvisOrb(
            state = if (uiState.isGeneratingVideo && orbState != OrbState.SPEAKING) OrbState.GENERATING_VIDEO else orbState,
            audioLevel = audioLevel,
            progress = when {
                orbState == OrbState.CALIBRATING -> calibrationProgress
                uiState.isGeneratingVideo -> uiState.videoProgress
                else -> 0f
            },
            onTap = {
                if (!hasMicPermission) {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    return@JarvisOrb
                }
                when (orbState) {
                    OrbState.SPEAKING -> {
                        voiceHelper.stopSpeaking()
                        startHandsFreeCycle()
                    }
                    OrbState.LISTENING -> {
                        voiceHelper.stopListening()
                        orbState = OrbState.IDLE
                    }
                    OrbState.CALIBRATING -> Unit
                    else -> startHandsFreeCycle()
                }
            },
            modifier = Modifier.align(Alignment.Center)
        )

        // Subtle icon-only voiceprint shield indicator (top-left, ZERO text)
        IconButton(
            onClick = {
                if (!hasMicPermission) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                else enrollOwnerVoice()
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 44.dp, start = 18.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    if (isOwnerEnrolled) Color(0xFF00DFC2).copy(alpha = 0.14f)
                    else Color(0xFFF6B93B).copy(alpha = 0.16f)
                )
        ) {
            Icon(
                imageVector = if (isOwnerEnrolled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = if (isOwnerEnrolled) Color(0xFF00DFC2) else Color(0xFFF6B93B),
                modifier = Modifier.size(19.dp)
            )
        }

        // Subtle icon-only settings button (top-right, ZERO text)
        IconButton(
            onClick = {
                voiceHelper.stopListening()
                showSettingsSheet = true
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 44.dp, end = 18.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.58f),
                modifier = Modifier.size(20.dp)
            )
        }

        // Subtle icon-only replay video button (bottom-center, appears ONLY when a video exists, ZERO text)
        if (uiState.activeVideo != null && !uiState.showVideoOverlay) {
            IconButton(
                onClick = onOpenVideo,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 52.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFA855F7).copy(alpha = 0.25f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFFE9D5FF),
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Full-screen zero-text generated video player overlay
        AnimatedVisibility(
            visible = uiState.showVideoOverlay && uiState.activeVideo != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val video = uiState.activeVideo
            if (video != null) {
                CinematicVideoPlayer(
                    video = video,
                    onSave = {
                        val saved = onSaveVideo()
                        if (settings.hapticsEnabled) {
                            if (saved) haptics.pulseActionComplete() else haptics.pulseRejected()
                        }
                    },
                    onClose = onCloseVideo
                )
            }
        }

        // Hidden Settings bottom sheet (opened only when user taps ⚙️)
        if (showSettingsSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSettingsSheet = false },
                sheetState = sheetState,
                containerColor = Color(0xFF0A1419)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Vera Voice Settings", style = MaterialTheme.typography.titleLarge, color = Color.White)

                    // Owner Voiceprint Calibration
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { enrollOwnerVoice() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Fingerprint, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(if (isOwnerEnrolled) "Re-train Voice" else "Enroll My Voice")
                        }
                        if (isOwnerEnrolled) {
                            OutlinedButton(
                                onClick = {
                                    verifier.clearEnrollment()
                                    isOwnerEnrolled = false
                                }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    SettingSwitchRow("Owner voice only", settings.ownerVoiceOnly) {
                        onUpdateSettings { s -> s.copy(ownerVoiceOnly = it) }
                    }
                    Text("Voice match strictness: ${(settings.voiceMatchThreshold * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB4BC))
                    Slider(
                        value = settings.voiceMatchThreshold,
                        onValueChange = { v -> onUpdateSettings { s -> s.copy(voiceMatchThreshold = v) } },
                        valueRange = 0.65f..0.95f
                    )

                    SettingSwitchRow("Auto-listen loop", settings.autoListenLoop) {
                        onUpdateSettings { s -> s.copy(autoListenLoop = it) }
                    }
                    SettingSwitchRow("Speaking haptics", settings.hapticsEnabled) {
                        onUpdateSettings { s -> s.copy(hapticsEnabled = it) }
                    }
                    SettingSwitchRow("Jarvis chimes", settings.chimesEnabled) {
                        onUpdateSettings { s -> s.copy(chimesEnabled = it) }
                    }

                    // Language
                    Text("Language", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.voiceLanguageTag == "en-IN",
                            onClick = { onUpdateSettings { it.copy(voiceLanguageTag = "en-IN") } },
                            label = { Text("English (IN)") }
                        )
                        FilterChip(
                            selected = settings.voiceLanguageTag == "ta-IN",
                            onClick = { onUpdateSettings { it.copy(voiceLanguageTag = "ta-IN") } },
                            label = { Text("தமிழ்") }
                        )
                    }

                    // Voice pitch/fluency
                    Text("Voice pitch (${"%.2f".format(settings.ttsPitch)})", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB4BC))
                    Slider(
                        value = settings.ttsPitch,
                        onValueChange = { v -> onUpdateSettings { s -> s.copy(ttsPitch = v) } },
                        valueRange = 0.7f..1.15f
                    )

                    // Free Realistic AI Video Engine
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Movie, null, tint = Color(0xFFA855F7), modifier = Modifier.size(18.dp))
                        Text("Free Video Engine", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VideoProviderMode.entries.forEach { vm ->
                            FilterChip(
                                selected = settings.videoProviderMode == vm,
                                onClick = { onUpdateSettings { it.copy(videoProviderMode = vm) } },
                                label = { Text(vm.displayName) }
                            )
                        }
                    }
                    if (settings.videoProviderMode != VideoProviderMode.FREE_CINEMATIC_FRAMES) {
                        OutlinedTextField(
                            value = settings.videoEndpoint,
                            onValueChange = { v -> onUpdateSettings { s -> s.copy(videoEndpoint = v) } },
                            label = { Text("Space / Server URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = settings.videoToken,
                            onValueChange = { v -> onUpdateSettings { s -> s.copy(videoToken = v) } },
                            label = { Text("Optional Token") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // AI Brain Provider
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF4CDAC0), modifier = Modifier.size(18.dp))
                        Text("AI Engine", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiProvider.entries.forEach { p ->
                            FilterChip(
                                selected = settings.aiProvider == p,
                                onClick = { onSelectAiProvider(p) },
                                label = { Text(p.displayName) }
                            )
                        }
                    }
                    if (settings.aiProvider != AiProvider.OFFLINE_LOCAL) {
                        OutlinedTextField(
                            value = settings.aiApiKey,
                            onValueChange = { v -> onUpdateSettings { s -> s.copy(aiApiKey = v) } },
                            label = { Text("API Key") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Smart Home Controller
                    Text("Controller", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ControllerMode.entries.forEach { c ->
                            FilterChip(
                                selected = settings.controllerMode == c,
                                onClick = { onUpdateSettings { it.copy(controllerMode = c) } },
                                label = { Text(c.displayName) }
                            )
                        }
                    }
                    if (settings.controllerMode != ControllerMode.SIMULATED) {
                        OutlinedTextField(
                            value = settings.controllerBaseUrl,
                            onValueChange = { v -> onUpdateSettings { s -> s.copy(controllerBaseUrl = v) } },
                            label = { Text("Controller URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Color.White)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
