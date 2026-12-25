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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.vera.open.accessibility.VeraAccessibilityService
import com.vera.open.data.business.GeneratedPoster
import com.vera.open.data.model.AiProvider
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.ControllerMode
import com.vera.open.data.model.CustomerInquiry
import com.vera.open.data.model.CustomerReview
import com.vera.open.data.model.VideoProviderMode
import com.vera.open.ui.VeraVoiceUiState
import com.vera.open.ui.components.BusinessAutoPanel
import com.vera.open.ui.components.CinematicVideoPlayer
import com.vera.open.ui.components.JarvisOrb
import com.vera.open.ui.components.OrbState
import com.vera.open.ui.components.StockAnalyzerPanel
import com.vera.open.voice.JarvisChimes
import com.vera.open.voice.JarvisHaptics
import com.vera.open.voice.VeraVoiceHelper
import com.vera.open.voice.VoiceprintVerifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure text-free Tony Stark JARVIS voice interface (Tamil-first).
 * - Zero words/cards/tabs on the main canvas.
 * - Tiny edge icon drawers open Stock & ETF Growth Analyzer (right) and Business Auto Studio (left).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisOrbScreen(
    uiState: VeraVoiceUiState,
    sharedLinkText: String?,
    onConsumeSharedLink: () -> Unit,
    takeDailyGreeting: () -> String?,
    onHandleLink: (String, (String) -> Unit) -> Unit,
    onProcessCommand: (
        text: String,
        onSpokenReply: (String) -> Unit,
        onApprovalAsked: (String) -> Unit,
        onVideoStarted: () -> Unit,
        onVideoReady: () -> Unit,
        onVideoFailed: () -> Unit
    ) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenVideo: () -> Unit,
    onCloseVideo: () -> Unit,
    onSaveVideo: () -> Boolean,
    onScanMarkets: () -> Unit,
    onGeneratePoster: (String, String, String) -> Unit,
    onSharePoster: (GeneratedPoster) -> Unit,
    onApproveAndSendReview: (CustomerReview) -> Unit,
    onToggleDevice: (String) -> Unit,
    onRunScene: (String) -> Unit,
    onResolveInquiry: (CustomerInquiry) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectAiProvider: (AiProvider) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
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
    var showStockSheet by remember { mutableStateOf(false) }
    var showBusinessSheet by remember { mutableStateOf(false) }
    var hasGreeted by remember { mutableStateOf(false) }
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

    fun speakWithHaptics(reply: String, afterApprovalAsk: Boolean = false) {
        orbState = if (afterApprovalAsk) OrbState.AWAITING_APPROVAL else OrbState.SPEAKING
        voiceHelper.speakFluent(
            text = reply,
            languageTag = settings.voiceLanguageTag,
            pitch = settings.ttsPitch,
            rate = settings.ttsRate,
            onStart = {
                orbState = if (afterApprovalAsk) OrbState.AWAITING_APPROVAL else OrbState.SPEAKING
                if (settings.hapticsEnabled) {
                    if (afterApprovalAsk) haptics.pulseApprovalNeeded()
                    else haptics.pulseSpeakingSyllable(0.8f)
                }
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
                    orbState = if (afterApprovalAsk || uiState.awaitingVoiceApproval) OrbState.AWAITING_APPROVAL else OrbState.IDLE
                    // Immediately re-listen after asking approval or in auto-listen loop!
                    if ((afterApprovalAsk || settings.autoListenLoop) && !showSettingsSheet && !uiState.showVideoOverlay && hasMicPermission) {
                        scope.launch {
                            delay(if (afterApprovalAsk) 260L else 420L)
                            if (!showSettingsSheet && !uiState.showVideoOverlay) {
                                startHandsFreeCycle()
                            }
                        }
                    }
                }
            }
        )
    }

    fun startSpeechRecognition() {
        orbState = if (uiState.awaitingVoiceApproval) OrbState.AWAITING_APPROVAL else OrbState.LISTENING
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
                    { reply -> speakWithHaptics(reply, afterApprovalAsk = false) },
                    { question -> speakWithHaptics(question, afterApprovalAsk = true) },
                    { orbState = OrbState.GENERATING_VIDEO },
                    {
                        if (settings.hapticsEnabled) haptics.pulseVideoReady()
                        if (settings.chimesEnabled) scope.launch { JarvisChimes.playComplete() }
                        orbState = OrbState.IDLE
                    },
                    {
                        if (settings.hapticsEnabled) haptics.pulseRejected()
                        speakWithHaptics("Video engine couldn't finish that one, boss.")
                    }
                )
            },
            onError = { errCode ->
                audioLevel = 0f
                if (errCode == SpeechRecognizer.ERROR_NO_MATCH || errCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    orbState = if (uiState.awaitingVoiceApproval) OrbState.AWAITING_APPROVAL else OrbState.IDLE
                    if (settings.autoListenLoop && !showSettingsSheet && !uiState.showVideoOverlay && hasMicPermission) {
                        scope.launch {
                            delay(550L)
                            if (!showSettingsSheet && !uiState.showVideoOverlay) {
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

                // Owner-only acoustic voiceprint verification gate (skips during rapid yes/no approval reply)
                if (settings.ownerVoiceOnly && verifier.isEnrolled && !uiState.awaitingVoiceApproval) {
                    orbState = OrbState.LISTENING
                    val (matched, _) = verifier.captureAndVerify(
                        durationMs = 950L,
                        threshold = settings.voiceMatchThreshold,
                        onLevel = { lvl -> audioLevel = lvl }
                    )
                    if (!matched) {
                        // STRICT owner-only mode: zero spoken reply, zero chime — completely ignores other voices!
                        audioLevel = 0f
                        orbState = OrbState.REJECTED
                        if (settings.hapticsEnabled) haptics.pulseRejected()
                        delay(550L)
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
                speakWithHaptics("பாஸ், உங்க வாய்ஸ் லாக் ஆயிடுச்சு. இனி உங்க வாய்ஸுக்கு மட்டும்தான் பதில் சொல்லுவேன்.")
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

    // Handle any link shared from YouTube, Instagram, GitHub, Chrome, etc.
    LaunchedEffect(sharedLinkText) {
        val incoming = sharedLinkText
        if (!incoming.isNullOrBlank()) {
            onConsumeSharedLink()
            voiceHelper.stopListening()
            orbState = OrbState.THINKING
            onHandleLink(incoming) { question ->
                speakWithHaptics(question, afterApprovalAsk = true)
            }
        }
    }

    // Smooth speaking vibration cadence even if TTS engine omits onRangeStart
    LaunchedEffect(orbState) {
        if (orbState == OrbState.SPEAKING || orbState == OrbState.AWAITING_APPROVAL) {
            var tick = 0
            while (orbState == OrbState.SPEAKING || orbState == OrbState.AWAITING_APPROVAL) {
                tick++
                val wave = 0.42f + ((tick % 5) * 0.12f)
                audioLevel = wave
                if (settings.hapticsEnabled && tick % 2 == 0) {
                    haptics.pulseSpeakingSyllable(wave)
                }
                delay(145L)
            }
        }
    }

    // Daily Tony Stark greeting + prompt to enroll voice if not locked yet + auto-listen loop
    LaunchedEffect(hasMicPermission) {
        if (!hasMicPermission) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            delay(500L)
            if (!hasGreeted) {
                hasGreeted = true
                if (!verifier.isEnrolled) {
                    speakWithHaptics("பாஸ், மேல இருக்கிற லாக் ஐகான் தட்டி மூணு வினாடி உங்க வாய்ஸ் பதிவு பண்ணுங்க. அப்போதான் உங்க வாய்ஸுக்கு மட்டும் பதில் சொல்லுவேன்.")
                    return@LaunchedEffect
                }
                val greeting = takeDailyGreeting()
                if (greeting != null) {
                    speakWithHaptics(greeting)
                    return@LaunchedEffect
                }
            }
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
                    colors = listOf(Color(0xFF071A24), Color(0xFF02070D), Color(0xFF010204))
                )
            )
    ) {
        // CENTER: Pure holographic Tony Stark Arc-Reactor Voice Orb — ZERO TEXT!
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

        // Top-left icon-only Voiceprint shield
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
                    if (isOwnerEnrolled) Color(0xFF19D3F3).copy(alpha = 0.16f)
                    else Color(0xFFFFB733).copy(alpha = 0.18f)
                )
        ) {
            Icon(
                imageVector = if (isOwnerEnrolled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = if (isOwnerEnrolled) Color(0xFF19D3F3) else Color(0xFFFFB733),
                modifier = Modifier.size(19.dp)
            )
        }

        // Top-center icon-only Link-Paste trigger (reads clipboard & asks by voice in Tamil!)
        IconButton(
            onClick = {
                val clipText = clipboard.getText()?.text.orEmpty()
                voiceHelper.stopListening()
                orbState = OrbState.THINKING
                onHandleLink(clipText) { question ->
                    speakWithHaptics(question, afterApprovalAsk = true)
                }
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 44.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    if (uiState.hasPendingLink) Color(0xFFFFB733).copy(alpha = 0.28f)
                    else Color.White.copy(alpha = 0.06f)
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                tint = if (uiState.hasPendingLink) Color(0xFFFFB733) else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }

        // Top-right icon-only hidden Settings trigger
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

        // Left-center edge icon-only Business Auto Studio trigger (Posters + Approvals)
        IconButton(
            onClick = {
                voiceHelper.stopListening()
                showBusinessSheet = true
            },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0xFFFFB733).copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = Icons.Rounded.Storefront,
                contentDescription = null,
                tint = Color(0xFFFFB733).copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
        }

        // Right-center edge icon-only Stock & ETF Growth Analyzer trigger
        IconButton(
            onClick = {
                voiceHelper.stopListening()
                showStockSheet = true
                if (uiState.marketSignals.isEmpty()) onScanMarkets()
            },
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0xFF19D3F3).copy(alpha = 0.14f))
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                contentDescription = null,
                tint = Color(0xFF38BDF8).copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp)
            )
        }

        // Bottom-center icon-only video replay button (only visible when a video exists)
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

        // Full-screen zero-text video overlay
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

        // Side Stock & ETF Growth Analyzer Sheet
        if (showStockSheet) {
            ModalBottomSheet(
                onDismissRequest = { showStockSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color(0xFF0A1419)
            ) {
                StockAnalyzerPanel(
                    signals = uiState.marketSignals,
                    isLoading = uiState.isScanningMarkets,
                    onRefresh = onScanMarkets,
                    onSpeakSummary = { text ->
                        showStockSheet = false
                        speakWithHaptics(text)
                    }
                )
            }
        }

        // Side Business Auto Studio Sheet (Posters + Approvals)
        if (showBusinessSheet) {
            ModalBottomSheet(
                onDismissRequest = { showBusinessSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color(0xFF0A1419)
            ) {
                BusinessAutoPanel(
                    profile = uiState.snapshot.profile,
                    devices = uiState.snapshot.devices,
                    scenes = uiState.snapshot.scenes,
                    reviews = uiState.snapshot.reviews,
                    inquiries = uiState.snapshot.inquiries,
                    latestPoster = uiState.latestPoster,
                    isGeneratingPoster = uiState.isGeneratingPoster,
                    onGeneratePoster = onGeneratePoster,
                    onSharePoster = onSharePoster,
                    onApproveAndSendReview = onApproveAndSendReview,
                    onToggleDevice = onToggleDevice,
                    onRunScene = onRunScene,
                    onResolveInquiry = onResolveInquiry
                )
            }
        }

        // Hidden Settings bottom sheet (opened only when tapping ⚙️)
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

                    // Accessibility Service quick toggle (enables hands-free navigation/scrolling/screen read)
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AccessibilityNew, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(
                            if (VeraAccessibilityService.isEnabled) "Accessibility Active (Manage)"
                            else "Enable Accessibility Control"
                        )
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

                    Text("Voice pitch (${"%.2f".format(settings.ttsPitch)})", style = MaterialTheme.typography.labelMedium, color = Color(0xFF9FB4BC))
                    Slider(
                        value = settings.ttsPitch,
                        onValueChange = { v -> onUpdateSettings { s -> s.copy(ttsPitch = v) } },
                        valueRange = 0.7f..1.15f
                    )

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

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFF19D3F3), modifier = Modifier.size(18.dp))
                        Text("AI Brain (Free live AI default)", style = MaterialTheme.typography.labelLarge, color = Color.White)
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
                            label = { Text("API Key (optional)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Smart Home Controller", style = MaterialTheme.typography.labelLarge, color = Color.White)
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
