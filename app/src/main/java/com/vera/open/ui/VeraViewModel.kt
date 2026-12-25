package com.vera.open.ui

import android.app.Application
import android.content.Intent
import android.media.AudioManager
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vera.open.actions.PhoneActionExecutor
import com.vera.open.data.ai.ConversationTurn
import com.vera.open.data.ai.LocalIntentEngine
import com.vera.open.data.ai.RemoteLlmEngine
import com.vera.open.data.ai.VeraCommand
import com.vera.open.data.business.GeneratedPoster
import com.vera.open.data.business.PosterGenerator
import com.vera.open.data.controller.HomeAssistantController
import com.vera.open.data.controller.SimulatedController
import com.vera.open.data.controller.SmartHomeController
import com.vera.open.data.controller.VeraLuupController
import com.vera.open.data.controller.estimatePowerWatts
import com.vera.open.data.creator.CreatorGrowthEngine
import com.vera.open.data.links.InspectedLink
import com.vera.open.data.links.LinkKind
import com.vera.open.data.links.LinkWorkflowEngine
import com.vera.open.data.local.VeraLocalStore
import com.vera.open.data.memory.VeraMemoryStore
import com.vera.open.data.model.AiProvider
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.CampaignPost
import com.vera.open.data.model.ControllerMode
import com.vera.open.data.model.CustomerReview
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.PostStatus
import com.vera.open.data.model.ReviewStatus
import com.vera.open.data.model.VeraSnapshot
import com.vera.open.data.model.VideoProviderMode
import com.vera.open.data.trading.MarketSignal
import com.vera.open.data.trading.MarketSignalEngine
import com.vera.open.data.video.FreeVideoEngine
import com.vera.open.data.video.GeneratedVideoResult
import com.vera.open.data.video.VideoMode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PendingVoiceApproval(
    val question: String,
    val confirmedReply: String,
    val commands: List<VeraCommand>
)

data class VeraVoiceUiState(
    val snapshot: VeraSnapshot,
    val isGeneratingVideo: Boolean = false,
    val videoProgress: Float = 0f,
    val activeVideo: GeneratedVideoResult? = null,
    val showVideoOverlay: Boolean = false,
    val awaitingVoiceApproval: Boolean = false,
    val hasPendingLink: Boolean = false,
    val marketSignals: List<MarketSignal> = emptyList(),
    val isScanningMarkets: Boolean = false,
    val latestPoster: GeneratedPoster? = null,
    val isGeneratingPoster: Boolean = false
)

class VeraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = VeraLocalStore(appContext)
    private val memoryStore = VeraMemoryStore(appContext)

    private val _voiceState = MutableStateFlow(VeraVoiceUiState(snapshot = store.load()))
    val voiceState: StateFlow<VeraVoiceUiState> = _voiceState.asStateFlow()

    private val history = mutableListOf<ConversationTurn>()
    private var pendingApproval: PendingVoiceApproval? = null
    private var pendingLink: InspectedLink? = null
    private var suggestedVideoPrompt: String? = null

    private fun activeController(mode: ControllerMode): SmartHomeController = when (mode) {
        ControllerMode.SIMULATED -> SimulatedController
        ControllerMode.VERA_LUUP -> VeraLuupController
        ControllerMode.HOME_ASSISTANT -> HomeAssistantController
    }

    private fun mutateSnapshot(transform: (VeraSnapshot) -> VeraSnapshot) {
        _voiceState.update { current ->
            val updated = transform(current.snapshot)
            store.save(updated)
            current.copy(snapshot = updated)
        }
    }

    fun takeDailyGreetingIfDue(): String? {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (!memoryStore.shouldGreetToday(today)) return null
        memoryStore.markGreetedToday(today)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val part = when (hour) {
            in 4..11 -> "morning"
            in 12..16 -> "afternoon"
            else -> "evening"
        }
        return if (_voiceState.value.snapshot.settings.strictTamilReplies ||
            _voiceState.value.snapshot.settings.voiceLanguageTag == "ta-IN"
        ) {
            "வணக்கம் பாஸ், எல்லா சிஸ்டமும் ஆன்லைன். என்ன டாஸ்க் பண்ணணும்?"
        } else {
            "Good $part, boss. All systems online. What's the task?"
        }
    }

    /**
     * Accepts any shared or pasted link (YouTube, Instagram, GitHub, or Web),
     * inspects real public metadata, and asks the user BY VOICE in Tamil what to do!
     */
    fun handleIncomingLink(rawText: String, onAskByVoice: (String) -> Unit) {
        val url = LinkWorkflowEngine.extractFirstUrl(rawText)
        if (url == null) {
            onAskByVoice("பாஸ், கிளிப்போர்ட்ல எந்த லிங்கும் கிடைக்கல. ஏதாச்சும் YouTube, Instagram, இல்ல GitHub லிங்க் காப்பி பண்ணி தட்டுங்க.")
            return
        }
        viewModelScope.launch {
            val inspected = LinkWorkflowEngine.inspect(url)
            pendingLink = inspected
            _voiceState.update { it.copy(hasPendingLink = true, awaitingVoiceApproval = true) }
            val forceTamil = _voiceState.value.snapshot.settings.strictTamilReplies ||
                _voiceState.value.snapshot.settings.voiceLanguageTag == "ta-IN"
            val q = if (forceTamil) inspected.buildTamilQuestion() else inspected.buildEnglishQuestion()
            recordTurn(url, q)
            onAskByVoice(q)
        }
    }

    /**
     * Handles voice input end-to-end:
     * - Evaluates YES/NO for pending voice approvals purely by voice.
     * - Answers what to do with a pasted/shared link and executes automatically.
     * - Parses instant intents or calls live conversational AI (Tamil-first Boss persona).
     */
    fun processVoiceCommand(
        spokenText: String,
        onSpokenReply: (String) -> Unit,
        onApprovalAsked: (String) -> Unit = {},
        onVideoStarted: () -> Unit = {},
        onVideoReady: () -> Unit = {},
        onVideoFailed: () -> Unit = {}
    ) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        val lower = clean.lowercase()

        // 0. If user pasted/shared a link and just replied by voice what task to run!
        val linkCtx = pendingLink
        if (linkCtx != null && pendingApproval == null) {
            if (LocalIntentEngine.isApprovalNo(clean)) {
                pendingLink = null
                _voiceState.update { it.copy(hasPendingLink = false, awaitingVoiceApproval = false) }
                onSpokenReply("சரி பாஸ், அந்த லிங்கை விட்டுட்டேன்.")
                return
            }
            pendingLink = null
            _voiceState.update { it.copy(hasPendingLink = false, awaitingVoiceApproval = false) }
            viewModelScope.launch {
                val wantsVideo = lower.contains("video") || lower.contains("வீடியோ") || lower.contains("ரீல்") || lower.contains("reel")
                val wantsAudit = lower.contains("view") || lower.contains("வியூ") || lower.contains("ரீச்") ||
                    lower.contains("reach") || lower.contains("hashtag") || lower.contains("title") ||
                    lower.contains("டைட்டில்") || lower.contains("ஹேஷ்டேக்") || lower.contains("அனலைஸ்") ||
                    lower.contains("analyze") || lower.contains("audit")

                if (wantsVideo && !wantsAudit) {
                    val prompt = linkCtx.title.ifBlank { "cinematic trending viral creator reel realistic 4k" }
                    startVideoGeneration(prompt = prompt, durationMinutes = 1, onStarted = onVideoStarted, onReady = onVideoReady, onFailed = onVideoFailed)
                    onSpokenReply("ஓகே பாஸ், அந்த லிங்க் டாபிக்ல இப்பவே ரியல் MP4 வீடியோ உருவாக்குறேன்.")
                    return@launch
                }

                if ((linkCtx.kind == LinkKind.YOUTUBE || linkCtx.kind == LinkKind.INSTAGRAM) && (wantsAudit || LocalIntentEngine.isApprovalYes(clean))) {
                    val audit = CreatorGrowthEngine.auditLink(linkCtx)
                    suggestedVideoPrompt = audit.suggestedVideoPrompt
                    pendingApproval = PendingVoiceApproval(
                        question = audit.toTamilSpokenReport(),
                        confirmedReply = "ஓகே பாஸ், புது ரியலிஸ்டிக் வீடியோ இப்பவே ஜெனரேட் பண்றேன்.",
                        commands = listOf(VeraCommand.GenerateVideo(audit.suggestedVideoPrompt))
                    )
                    _voiceState.update { it.copy(awaitingVoiceApproval = true) }
                    onApprovalAsked(audit.toTamilSpokenReport())
                    return@launch
                }

                // General repo / web link task via live Tamil AI brain
                val taskPrompt = "User shared link (${linkCtx.kind.name}): ${linkCtx.url}. " +
                    "Title: ${linkCtx.title}. Description: ${linkCtx.description}. ${linkCtx.extraInfo}. " +
                    "User asked: $clean. Give a crisp, practical spoken Tamil answer addressing them as பாஸ்."
                val current = _voiceState.value.snapshot
                val aiResp = RemoteLlmEngine.respond(
                    prompt = taskPrompt,
                    settings = current.settings,
                    devices = current.devices,
                    scenes = current.scenes,
                    reviews = current.reviews,
                    businessName = current.profile.name,
                    memorySummary = memoryStore.buildPromptSummary(),
                    history = history.toList()
                )
                recordTurn(clean, aiResp.replyText)
                onSpokenReply(aiResp.replyText)
            }
            return
        }

        // 1. Voice-only approval check
        val pending = pendingApproval
        if (pending != null) {
            when {
                LocalIntentEngine.isApprovalYes(clean) -> {
                    pendingApproval = null
                    _voiceState.update { it.copy(awaitingVoiceApproval = false) }
                    viewModelScope.launch {
                        val spokenExtras = executeCommandsAutomatically(
                            pending.commands,
                            onVideoStarted,
                            onVideoReady,
                            onVideoFailed
                        )
                        val reply = spokenExtras.ifBlank { pending.confirmedReply }
                        recordTurn(clean, reply)
                        onSpokenReply(reply)
                    }
                    return
                }
                LocalIntentEngine.isApprovalNo(clean) -> {
                    pendingApproval = null
                    _voiceState.update { it.copy(awaitingVoiceApproval = false) }
                    val cancelReply = "சரி பாஸ், கேன்சல் பண்ணிட்டேன்."
                    recordTurn(clean, cancelReply)
                    onSpokenReply(cancelReply)
                    return
                }
                else -> {
                    onApprovalAsked(pending.question)
                    return
                }
            }
        }

        // 2. Normal command / live conversation turn
        val current = _voiceState.value.snapshot
        viewModelScope.launch {
            val response = RemoteLlmEngine.respond(
                prompt = clean,
                settings = current.settings,
                devices = current.devices,
                scenes = current.scenes,
                reviews = current.reviews,
                businessName = current.profile.name,
                memorySummary = memoryStore.buildPromptSummary(),
                history = history.toList()
            )

            // Sensitive action -> ask by voice instead of popping a text dialog!
            if (response.requiresVoiceApproval && response.commands.isNotEmpty() && response.approvalQuestion.isNotBlank()) {
                pendingApproval = PendingVoiceApproval(
                    question = response.approvalQuestion,
                    confirmedReply = response.replyText,
                    commands = response.commands
                )
                _voiceState.update { it.copy(awaitingVoiceApproval = true) }
                recordTurn(clean, response.approvalQuestion)
                onApprovalAsked(response.approvalQuestion)
                return@launch
            }

            val dynamicReply = executeCommandsAutomatically(
                response.commands,
                onVideoStarted,
                onVideoReady,
                onVideoFailed
            )
            val finalReply = dynamicReply.ifBlank { response.replyText }
            recordTurn(clean, finalReply)
            onSpokenReply(finalReply)
        }
    }

    private fun recordTurn(user: String, assistant: String) {
        history.add(ConversationTurn("user", user))
        history.add(ConversationTurn("assistant", assistant))
        while (history.size > 12) history.removeAt(0)
    }

    private suspend fun executeCommandsAutomatically(
        commands: List<VeraCommand>,
        onVideoStarted: () -> Unit,
        onVideoReady: () -> Unit,
        onVideoFailed: () -> Unit
    ): String {
        val settings = _voiceState.value.snapshot.settings
        val spokenResponses = mutableListOf<String>()

        for (cmd in commands) {
            when (cmd) {
                is VeraCommand.ToggleDevice -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: continue
                    viewModelScope.launch { activeController(settings.controllerMode).setSwitch(settings, d, cmd.turnOn) }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) dev.copy(isOn = cmd.turnOn).let { it.copy(powerWatts = estimatePowerWatts(it)) } else dev
                        })
                    }
                }
                is VeraCommand.DimDevice -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: continue
                    viewModelScope.launch { activeController(settings.controllerMode).setDimmer(settings, d, cmd.brightness) }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) dev.copy(isOn = cmd.brightness > 0, brightness = cmd.brightness).let { it.copy(powerWatts = estimatePowerWatts(it)) } else dev
                        })
                    }
                }
                is VeraCommand.SetLock -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: continue
                    viewModelScope.launch { activeController(settings.controllerMode).setLock(settings, d, cmd.locked) }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) dev.copy(isLocked = cmd.locked) else dev
                        })
                    }
                }
                is VeraCommand.SetThermostat -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: continue
                    viewModelScope.launch { activeController(settings.controllerMode).setThermostat(settings, d, cmd.targetTemp, HvacMode.COOL) }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) dev.copy(isOn = true, hvacMode = HvacMode.COOL, targetTemp = cmd.targetTemp).let { it.copy(powerWatts = estimatePowerWatts(it)) } else dev
                        })
                    }
                }
                is VeraCommand.RunScene -> runScene(cmd.sceneId)
                is VeraCommand.ArmSecurity -> mutateSnapshot { snap -> snap.copy(settings = snap.settings.copy(securityArmed = true)) }
                is VeraCommand.CreateOfferPost -> {
                    val post = CampaignPost(
                        id = "post_${UUID.randomUUID().toString().take(8)}",
                        title = cmd.title,
                        caption = cmd.caption,
                        offerTag = cmd.offerTag,
                        status = PostStatus.DRAFT
                    )
                    mutateSnapshot { snap -> snap.copy(posts = listOf(post) + snap.posts) }
                }
                is VeraCommand.GenerateVideo -> startVideoGeneration(
                    prompt = cmd.prompt,
                    durationMinutes = cmd.durationMinutes,
                    onStarted = onVideoStarted,
                    onReady = onVideoReady,
                    onFailed = onVideoFailed
                )
                is VeraCommand.SetFlashlight -> PhoneActionExecutor.setFlashlight(appContext, cmd.enabled)
                is VeraCommand.AdjustVolume -> PhoneActionExecutor.adjustVolume(
                    appContext,
                    if (cmd.increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                )
                is VeraCommand.SetMute -> PhoneActionExecutor.setMute(appContext, cmd.muted)
                is VeraCommand.MediaControl -> PhoneActionExecutor.dispatchMediaKey(appContext, cmd.action)
                is VeraCommand.OpenApp -> PhoneActionExecutor.openAppByName(appContext, cmd.appKey)
                is VeraCommand.SearchYouTube -> PhoneActionExecutor.searchYouTube(appContext, cmd.query)
                is VeraCommand.SearchWeb -> PhoneActionExecutor.searchWeb(appContext, cmd.query)
                is VeraCommand.SetAlarm -> PhoneActionExecutor.setAlarm(appContext, cmd.hour, cmd.minute)
                is VeraCommand.SetTimer -> PhoneActionExecutor.setTimer(appContext, cmd.seconds)
                is VeraCommand.DialNumber -> PhoneActionExecutor.openDialer(appContext, cmd.number)
                is VeraCommand.SendWhatsApp -> PhoneActionExecutor.openWhatsAppMessage(appContext, cmd.text)
                is VeraCommand.NavAction -> {
                    val ok = PhoneActionExecutor.performAccessibilityNav(cmd.key)
                    if (!ok) {
                        spokenResponses.add("Boss, enable Vera Accessibility in settings so I can control screen navigation.")
                    }
                }
                is VeraCommand.ScrollAction -> {
                    val ok = PhoneActionExecutor.performAccessibilityScroll(cmd.direction)
                    if (!ok) {
                        spokenResponses.add("Enable Vera Accessibility in settings so I can scroll for you, boss.")
                    }
                }
                is VeraCommand.TapText -> {
                    val ok = PhoneActionExecutor.tapScreenLabel(cmd.label)
                    if (!ok) spokenResponses.add("Couldn't tap ${cmd.label} right now, boss.")
                }
                VeraCommand.ReadScreen -> spokenResponses.add(PhoneActionExecutor.readScreenText())
                VeraCommand.QueryBattery -> spokenResponses.add(PhoneActionExecutor.getBatteryReport(appContext))
                VeraCommand.QueryTime -> spokenResponses.add(PhoneActionExecutor.getCurrentTimeReport())
                VeraCommand.QueryDate -> spokenResponses.add(PhoneActionExecutor.getCurrentDateReport())
                is VeraCommand.RememberNote -> memoryStore.addNote(cmd.text)
                is VeraCommand.ForgetNote -> {
                    val count = memoryStore.forgetMatching(cmd.query)
                    spokenResponses.add(if (count > 0) "Done, boss. Removed $count memory note." else "Nothing matched that in memory, boss.")
                }
                VeraCommand.ListMemories -> {
                    val notes = memoryStore.listNotes()
                    spokenResponses.add(
                        if (notes.isEmpty()) "Your memory vault is empty, boss."
                        else "Here's what I remember, boss: ${notes.take(4).joinToString(". ") { it.text }}"
                    )
                }
                is VeraCommand.AnalyzeStock -> {
                    val signal = MarketSignalEngine.analyze(cmd.symbol)
                    spokenResponses.add(
                        signal?.toSpokenSummary()
                            ?: "பாஸ், ${cmd.symbol} லைவ் டேட்டா இப்போ எடுக்க முடியல."
                    )
                }
                is VeraCommand.AnalyzeCreatorViews -> {
                    spokenResponses.add(CreatorGrowthEngine.generalTamilAdvice(cmd.platform))
                }
                is VeraCommand.GeneratePoster -> {
                    generateBusinessPoster(cmd.title, cmd.badge, "")
                }
            }
        }
        return spokenResponses.joinToString(" ")
    }

    fun scanTopMarkets() {
        val watchlist = listOf("NIFTYBEES.NS", "GOLDBEES.NS", "RELIANCE.NS", "TCS.NS", "HDFCBANK.NS", "SPY", "QQQ", "NVDA")
        _voiceState.update { it.copy(isScanningMarkets = true) }
        viewModelScope.launch {
            val results = watchlist.map { sym ->
                async { MarketSignalEngine.analyze(sym) }
            }.awaitAll().filterNotNull()
            _voiceState.update { it.copy(marketSignals = results, isScanningMarkets = false) }
        }
    }

    fun generateBusinessPoster(title: String, badge: String, caption: String) {
        val profile = _voiceState.value.snapshot.profile
        _voiceState.update { it.copy(isGeneratingPoster = true) }
        viewModelScope.launch {
            val poster = PosterGenerator.generate(
                context = appContext,
                businessName = profile.name,
                title = title,
                offerBadge = badge,
                caption = caption,
                contactPhone = profile.phone
            )
            _voiceState.update { it.copy(latestPoster = poster, isGeneratingPoster = false) }
        }
    }

    fun sharePoster(poster: GeneratedPoster) {
        runCatching {
            val file = File(poster.localPath)
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "${poster.title} (${poster.offerBadge}) — ${poster.caption}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(share, "Share Poster").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }
    }

    fun approveAndSendReview(review: CustomerReview) {
        mutateSnapshot { snap ->
            snap.copy(
                reviews = snap.reviews.map { r ->
                    if (r.id == review.id) r.copy(status = ReviewStatus.POSTED, postedReply = r.aiDraftReply) else r
                }
            )
        }
        PhoneActionExecutor.openWhatsAppMessage(appContext, review.aiDraftReply)
    }

    fun toggleDeviceById(deviceId: String) {
        val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == deviceId } ?: return
        val settings = _voiceState.value.snapshot.settings
        if (d.type == DeviceType.LOCK) {
            val nextLock = !d.isLocked
            viewModelScope.launch { activeController(settings.controllerMode).setLock(settings, d, nextLock) }
            mutateSnapshot { snap -> snap.copy(devices = snap.devices.map { if (it.id == deviceId) it.copy(isLocked = nextLock) else it }) }
        } else {
            val nextOn = !d.isOn
            viewModelScope.launch { activeController(settings.controllerMode).setSwitch(settings, d, nextOn) }
            mutateSnapshot { snap ->
                snap.copy(devices = snap.devices.map {
                    if (it.id == deviceId) it.copy(isOn = nextOn).let { u -> u.copy(powerWatts = estimatePowerWatts(u)) } else it
                })
            }
        }
    }

    fun triggerScene(sceneId: String) {
        runScene(sceneId)
    }

    fun resolveInquiry(inquiry: com.vera.open.data.model.CustomerInquiry) {
        mutateSnapshot { snap ->
            snap.copy(inquiries = snap.inquiries.map { if (it.id == inquiry.id) it.copy(resolved = true) else it })
        }
        PhoneActionExecutor.openWhatsAppMessage(appContext, inquiry.aiDraftReply)
    }

    private fun runScene(sceneId: String) {
        val scene = _voiceState.value.snapshot.scenes.firstOrNull { it.id == sceneId } ?: return
        mutateSnapshot { snap ->
            snap.copy(
                devices = snap.devices.map { dev ->
                    val action = scene.actions.firstOrNull { it.deviceId == dev.id } ?: return@map dev
                    val next = when (action.action.uppercase()) {
                        "ON" -> dev.copy(isOn = true, brightness = action.value.toIntOrNull() ?: dev.brightness)
                        "OFF" -> dev.copy(isOn = false, hvacMode = if (dev.type == DeviceType.THERMOSTAT) HvacMode.OFF else dev.hvacMode)
                        "DIM" -> dev.copy(isOn = true, brightness = action.value.toIntOrNull() ?: 50)
                        "LOCK" -> dev.copy(isLocked = true)
                        "SET_TEMP" -> dev.copy(isOn = true, hvacMode = HvacMode.COOL, targetTemp = action.value.toFloatOrNull() ?: 22f)
                        else -> dev
                    }
                    next.copy(powerWatts = estimatePowerWatts(next))
                }
            )
        }
    }

    fun startVideoGeneration(
        prompt: String,
        durationMinutes: Int = 1,
        onStarted: () -> Unit = {},
        onReady: () -> Unit = {},
        onFailed: () -> Unit = {}
    ) {
        val s = _voiceState.value.snapshot.settings
        val mode = when (s.videoProviderMode) {
            VideoProviderMode.FREE_CINEMATIC_FRAMES -> VideoMode.FREE_CINEMATIC_FRAMES
            VideoProviderMode.HF_SPACE_GRADIO -> VideoMode.HF_SPACE_GRADIO
            VideoProviderMode.LOCAL_VIDEO_API -> VideoMode.LOCAL_VIDEO_API
        }
        val useTamil = s.strictTamilReplies || s.voiceLanguageTag == "ta-IN"
        _voiceState.update { it.copy(isGeneratingVideo = true, videoProgress = 0.05f) }
        onStarted()

        viewModelScope.launch {
            val result = FreeVideoEngine.generate(
                context = appContext,
                prompt = prompt,
                mode = mode,
                durationMinutes = durationMinutes,
                isTamil = useTamil,
                customEndpoint = s.videoEndpoint,
                bearerToken = s.videoToken,
                aiBaseUrl = if (s.aiApiKey.isNotBlank()) s.aiBaseUrl else "",
                aiModel = if (s.aiApiKey.isNotBlank()) s.aiModel else "",
                aiApiKey = s.aiApiKey,
                onProgress = { prog -> _voiceState.update { it.copy(videoProgress = prog) } }
            )
            when (result) {
                is GeneratedVideoResult.Mp4File, is GeneratedVideoResult.CinematicFrames -> {
                    _voiceState.update {
                        it.copy(
                            isGeneratingVideo = false,
                            videoProgress = 1f,
                            activeVideo = result,
                            showVideoOverlay = true
                        )
                    }
                    onReady()
                }
                is GeneratedVideoResult.Failed -> {
                    _voiceState.update { it.copy(isGeneratingVideo = false, videoProgress = 0f) }
                    onFailed()
                }
            }
        }
    }

    fun openAccessibilitySettings() {
        PhoneActionExecutor.openAppByName(appContext, "accessibility")
    }

    fun openVideoOverlay() {
        if (_voiceState.value.activeVideo != null) {
            _voiceState.update { it.copy(showVideoOverlay = true) }
        }
    }

    fun closeVideoOverlay() {
        _voiceState.update { it.copy(showVideoOverlay = false) }
    }

    fun saveActiveVideoToGallery(): Boolean {
        val v = _voiceState.value.activeVideo ?: return false
        return when (v) {
            is GeneratedVideoResult.Mp4File -> FreeVideoEngine.saveVideoOrFrameToGallery(appContext, v.localPath, true)
            is GeneratedVideoResult.CinematicFrames -> {
                var anySaved = false
                v.framePaths.forEach { path ->
                    if (FreeVideoEngine.saveVideoOrFrameToGallery(appContext, path, false)) anySaved = true
                }
                anySaved
            }
            is GeneratedVideoResult.Failed -> false
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        mutateSnapshot { snap -> snap.copy(settings = transform(snap.settings)) }
    }

    fun selectAiProvider(provider: AiProvider) {
        updateSettings { s ->
            s.copy(aiProvider = provider, aiBaseUrl = provider.defaultBaseUrl, aiModel = provider.defaultModel)
        }
    }
}
