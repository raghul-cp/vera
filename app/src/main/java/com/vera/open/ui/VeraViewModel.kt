package com.vera.open.ui

import android.app.Application
import android.media.AudioManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vera.open.actions.PhoneActionExecutor
import com.vera.open.data.ai.RemoteLlmEngine
import com.vera.open.data.ai.VeraCommand
import com.vera.open.data.controller.HomeAssistantController
import com.vera.open.data.controller.SimulatedController
import com.vera.open.data.controller.SmartHomeController
import com.vera.open.data.controller.VeraLuupController
import com.vera.open.data.controller.estimatePowerWatts
import com.vera.open.data.local.VeraLocalStore
import com.vera.open.data.model.AiProvider
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.CampaignPost
import com.vera.open.data.model.ControllerMode
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.PostStatus
import com.vera.open.data.model.VeraSnapshot
import com.vera.open.data.model.VideoProviderMode
import com.vera.open.data.video.FreeVideoEngine
import com.vera.open.data.video.GeneratedVideoResult
import com.vera.open.data.video.VideoMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class VeraVoiceUiState(
    val snapshot: VeraSnapshot,
    val isGeneratingVideo: Boolean = false,
    val videoProgress: Float = 0f,
    val activeVideo: GeneratedVideoResult? = null,
    val showVideoOverlay: Boolean = false
)

class VeraViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = VeraLocalStore(appContext)
    private val _voiceState = MutableStateFlow(VeraVoiceUiState(snapshot = store.load()))
    val voiceState: StateFlow<VeraVoiceUiState> = _voiceState.asStateFlow()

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

    /**
     * Parses spoken input via LocalIntentEngine + optional Remote LLM,
     * automatically executes smart home, phone, and video commands, and
     * invokes [onSpokenReply] with the concise fluent response.
     */
    fun processVoiceCommand(
        spokenText: String,
        onSpokenReply: (String) -> Unit,
        onVideoStarted: () -> Unit = {},
        onVideoReady: () -> Unit = {},
        onVideoFailed: () -> Unit = {}
    ) {
        val current = _voiceState.value.snapshot
        viewModelScope.launch {
            val response = RemoteLlmEngine.respond(
                prompt = spokenText,
                settings = current.settings,
                devices = current.devices,
                scenes = current.scenes,
                reviews = current.reviews,
                businessName = current.profile.name
            )
            executeCommandsAutomatically(response.commands, onVideoStarted, onVideoReady, onVideoFailed)
            onSpokenReply(response.replyText)
        }
    }

    private fun executeCommandsAutomatically(
        commands: List<VeraCommand>,
        onVideoStarted: () -> Unit,
        onVideoReady: () -> Unit,
        onVideoFailed: () -> Unit
    ) {
        val settings = _voiceState.value.snapshot.settings
        commands.forEach { cmd ->
            when (cmd) {
                is VeraCommand.ToggleDevice -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: return@forEach
                    viewModelScope.launch {
                        activeController(settings.controllerMode).setSwitch(settings, d, cmd.turnOn)
                    }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) {
                                val next = dev.copy(isOn = cmd.turnOn)
                                next.copy(powerWatts = estimatePowerWatts(next))
                            } else dev
                        })
                    }
                }

                is VeraCommand.DimDevice -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: return@forEach
                    viewModelScope.launch {
                        activeController(settings.controllerMode).setDimmer(settings, d, cmd.brightness)
                    }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) {
                                val next = dev.copy(isOn = cmd.brightness > 0, brightness = cmd.brightness)
                                next.copy(powerWatts = estimatePowerWatts(next))
                            } else dev
                        })
                    }
                }

                is VeraCommand.SetLock -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: return@forEach
                    viewModelScope.launch {
                        activeController(settings.controllerMode).setLock(settings, d, cmd.locked)
                    }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) dev.copy(isLocked = cmd.locked) else dev
                        })
                    }
                }

                is VeraCommand.SetThermostat -> {
                    val d = _voiceState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: return@forEach
                    viewModelScope.launch {
                        activeController(settings.controllerMode).setThermostat(settings, d, cmd.targetTemp, HvacMode.COOL)
                    }
                    mutateSnapshot { snap ->
                        snap.copy(devices = snap.devices.map { dev ->
                            if (dev.id == cmd.deviceId) {
                                val next = dev.copy(isOn = true, hvacMode = HvacMode.COOL, targetTemp = cmd.targetTemp)
                                next.copy(powerWatts = estimatePowerWatts(next))
                            } else dev
                        })
                    }
                }

                is VeraCommand.RunScene -> runScene(cmd.sceneId)

                is VeraCommand.ArmSecurity -> {
                    mutateSnapshot { snap -> snap.copy(settings = snap.settings.copy(securityArmed = true)) }
                }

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

                is VeraCommand.GenerateVideo -> {
                    startVideoGeneration(cmd.prompt, onVideoStarted, onVideoReady, onVideoFailed)
                }

                is VeraCommand.SetFlashlight -> PhoneActionExecutor.setFlashlight(appContext, cmd.enabled)

                is VeraCommand.AdjustVolume -> PhoneActionExecutor.adjustVolume(
                    appContext,
                    if (cmd.increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                )

                is VeraCommand.OpenApp -> PhoneActionExecutor.openAppByName(appContext, cmd.appKey)

                is VeraCommand.SearchYouTube -> PhoneActionExecutor.searchYouTube(appContext, cmd.query)

                is VeraCommand.SearchWeb -> PhoneActionExecutor.searchWeb(appContext, cmd.query)

                is VeraCommand.SetAlarm -> PhoneActionExecutor.setAlarm(appContext, cmd.hour, cmd.minute)
            }
        }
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
        _voiceState.update { it.copy(isGeneratingVideo = true, videoProgress = 0.08f) }
        onStarted()

        viewModelScope.launch {
            val result = FreeVideoEngine.generate(
                context = appContext,
                prompt = prompt,
                mode = mode,
                customEndpoint = s.videoEndpoint,
                bearerToken = s.videoToken,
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
