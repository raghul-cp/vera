package com.vera.open.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vera.open.data.ai.LocalIntentEngine
import com.vera.open.data.ai.RemoteLlmEngine
import com.vera.open.data.ai.VeraCommand
import com.vera.open.data.controller.HomeAssistantController
import com.vera.open.data.controller.SimulatedController
import com.vera.open.data.controller.SmartHomeController
import com.vera.open.data.controller.VeraLuupController
import com.vera.open.data.controller.estimatePowerWatts
import com.vera.open.data.local.VeraLocalStore
import com.vera.open.data.model.ActivityEvent
import com.vera.open.data.model.AiProvider
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.AutomationScene
import com.vera.open.data.model.CampaignPost
import com.vera.open.data.model.ChatMessage
import com.vera.open.data.model.ChatRole
import com.vera.open.data.model.ControllerMode
import com.vera.open.data.model.CustomerReview
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.EventCategory
import com.vera.open.data.model.EventSeverity
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.PostStatus
import com.vera.open.data.model.ReviewStatus
import com.vera.open.data.model.SceneAction
import com.vera.open.data.model.SmartDevice
import com.vera.open.data.model.TriggerType
import com.vera.open.data.model.VeraSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PendingUnlockRequest(
    val deviceId: String,
    val deviceName: String
)

data class VeraUiState(
    val snapshot: VeraSnapshot,
    val selectedRoom: String = "All",
    val isAiThinking: Boolean = false,
    val isTestingConnection: Boolean = false,
    val statusBanner: String? = null,
    val pendingUnlock: PendingUnlockRequest? = null,
    val exportedJsonPreview: String? = null
)

class VeraViewModel(application: Application) : AndroidViewModel(application) {

    private val store = VeraLocalStore(application.applicationContext)
    private val _uiState = MutableStateFlow(VeraUiState(snapshot = store.load()))
    val uiState: StateFlow<VeraUiState> = _uiState.asStateFlow()

    private fun activeController(mode: ControllerMode): SmartHomeController = when (mode) {
        ControllerMode.SIMULATED -> SimulatedController
        ControllerMode.VERA_LUUP -> VeraLuupController
        ControllerMode.HOME_ASSISTANT -> HomeAssistantController
    }

    private fun mutateSnapshot(transform: (VeraSnapshot) -> VeraSnapshot) {
        _uiState.update { current ->
            val updated = transform(current.snapshot)
            store.save(updated)
            current.copy(snapshot = updated)
        }
    }

    private fun appendEvent(
        category: EventCategory,
        title: String,
        detail: String,
        severity: EventSeverity = EventSeverity.INFO
    ) {
        val event = ActivityEvent(
            id = "ev_${UUID.randomUUID().toString().take(8)}",
            timestampLabel = nowShortTime(),
            category = category,
            title = title,
            detail = detail,
            severity = severity
        )
        mutateSnapshot { snap ->
            snap.copy(events = (listOf(event) + snap.events).take(40))
        }
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun selectRoom(room: String) {
        _uiState.update { it.copy(selectedRoom = room) }
    }

    // --- Smart Home Device Controls ---

    fun toggleDevice(deviceId: String) {
        val device = _uiState.value.snapshot.devices.firstOrNull { it.id == deviceId } ?: return
        if (device.type == DeviceType.LOCK) {
            requestLockToggle(device)
            return
        }
        val targetOn = !device.isOn
        val settings = _uiState.value.snapshot.settings
        viewModelScope.launch {
            val result = activeController(settings.controllerMode).setSwitch(settings, device, targetOn)
            mutateSnapshot { snap ->
                snap.copy(
                    devices = snap.devices.map { d ->
                        if (d.id == deviceId) {
                            val updated = d.copy(
                                isOn = targetOn,
                                hvacMode = if (d.type == DeviceType.THERMOSTAT) {
                                    if (targetOn) (if (d.hvacMode == HvacMode.OFF) HvacMode.COOL else d.hvacMode) else HvacMode.OFF
                                } else d.hvacMode,
                                lastUpdatedLabel = "Just now"
                            )
                            updated.copy(powerWatts = estimatePowerWatts(updated))
                        } else d
                    }
                )
            }
            appendEvent(
                EventCategory.HOME,
                "${device.name} turned ${if (targetOn) "ON" else "OFF"}",
                if (result.ok) "${settings.controllerMode.displayName} updated." else "Updated locally (${result.message}).",
                if (result.ok) EventSeverity.SUCCESS else EventSeverity.WARNING
            )
        }
    }

    fun setBrightness(deviceId: String, brightness: Int) {
        val clamped = brightness.coerceIn(0, 100)
        val device = _uiState.value.snapshot.devices.firstOrNull { it.id == deviceId } ?: return
        val settings = _uiState.value.snapshot.settings
        mutateSnapshot { snap ->
            snap.copy(
                devices = snap.devices.map { d ->
                    if (d.id == deviceId) {
                        val updated = d.copy(brightness = clamped, isOn = clamped > 0, lastUpdatedLabel = "Just now")
                        updated.copy(powerWatts = estimatePowerWatts(updated))
                    } else d
                }
            )
        }
        viewModelScope.launch {
            activeController(settings.controllerMode).setDimmer(settings, device, clamped)
        }
    }

    fun setThermostat(deviceId: String, targetTemp: Float, mode: HvacMode? = null) {
        val clampedTemp = targetTemp.coerceIn(16f, 30f)
        val device = _uiState.value.snapshot.devices.firstOrNull { it.id == deviceId } ?: return
        val nextMode = mode ?: if (device.hvacMode == HvacMode.OFF) HvacMode.COOL else device.hvacMode
        val settings = _uiState.value.snapshot.settings
        mutateSnapshot { snap ->
            snap.copy(
                devices = snap.devices.map { d ->
                    if (d.id == deviceId) {
                        val updated = d.copy(
                            targetTemp = clampedTemp,
                            hvacMode = nextMode,
                            isOn = nextMode != HvacMode.OFF,
                            lastUpdatedLabel = "Just now"
                        )
                        updated.copy(powerWatts = estimatePowerWatts(updated))
                    } else d
                }
            )
        }
        viewModelScope.launch {
            activeController(settings.controllerMode).setThermostat(settings, device, clampedTemp, nextMode)
        }
    }

    fun requestLockToggle(device: SmartDevice) {
        val settings = _uiState.value.snapshot.settings
        if (device.isLocked && settings.confirmSensitiveActions) {
            _uiState.update { it.copy(pendingUnlock = PendingUnlockRequest(device.id, device.name)) }
        } else {
            applyLockState(device.id, !device.isLocked)
        }
    }

    fun confirmUnlockWithPin(pin: String): Boolean {
        val req = _uiState.value.pendingUnlock ?: return false
        val expected = _uiState.value.snapshot.settings.securityPin
        if (pin == expected) {
            _uiState.update { it.copy(pendingUnlock = null) }
            applyLockState(req.deviceId, locked = false)
            return true
        }
        return false
    }

    fun dismissUnlockDialog() {
        _uiState.update { it.copy(pendingUnlock = null) }
    }

    private fun applyLockState(deviceId: String, locked: Boolean) {
        val device = _uiState.value.snapshot.devices.firstOrNull { it.id == deviceId } ?: return
        val settings = _uiState.value.snapshot.settings
        viewModelScope.launch {
            activeController(settings.controllerMode).setLock(settings, device, locked)
            mutateSnapshot { snap ->
                snap.copy(
                    devices = snap.devices.map { d ->
                        if (d.id == deviceId) d.copy(isLocked = locked, lastUpdatedLabel = "Just now") else d
                    }
                )
            }
            appendEvent(
                EventCategory.SECURITY,
                "${device.name} ${if (locked) "LOCKED" else "UNLOCKED"}",
                if (locked) "Entrance secured." else "Unlocked with user authorization.",
                if (locked) EventSeverity.SUCCESS else EventSeverity.WARNING
            )
        }
    }

    fun toggleSecurityArmed() {
        val next = !_uiState.value.snapshot.settings.securityArmed
        mutateSnapshot { snap ->
            snap.copy(settings = snap.settings.copy(securityArmed = next))
        }
        appendEvent(
            EventCategory.SECURITY,
            if (next) "Security system ARMED" else "Security system DISARMED",
            if (next) "Motion alerts and lock safeguards active." else "Monitoring switched to standard mode.",
            if (next) EventSeverity.SUCCESS else EventSeverity.INFO
        )
    }

    fun addDevice(name: String, room: String, type: DeviceType) {
        if (name.isBlank()) return
        val dev = SmartDevice(
            id = "dev_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            room = room.trim().ifBlank { "General" },
            type = type,
            isOn = type == DeviceType.CAMERA || type == DeviceType.SENSOR,
            isLocked = type == DeviceType.LOCK,
            batteryPct = if (type == DeviceType.LOCK || type == DeviceType.SENSOR) 100 else null,
            powerWatts = if (type == DeviceType.CAMERA) 6 else 0,
            lastUpdatedLabel = "Added just now"
        )
        mutateSnapshot { snap -> snap.copy(devices = snap.devices + dev) }
        appendEvent(EventCategory.HOME, "Added ${dev.name}", "Assigned to ${dev.room} (${dev.type.name}).", EventSeverity.SUCCESS)
        showBanner("Added ${dev.name}")
    }

    fun acknowledgeMotion(deviceId: String) {
        mutateSnapshot { snap ->
            snap.copy(
                devices = snap.devices.map { d ->
                    if (d.id == deviceId) d.copy(motionDetected = false, lastUpdatedLabel = "Checked") else d
                }
            )
        }
        showBanner("Motion alert acknowledged")
    }

    // --- Automation Scenes ---

    fun toggleSceneEnabled(sceneId: String) {
        mutateSnapshot { snap ->
            snap.copy(
                scenes = snap.scenes.map { sc ->
                    if (sc.id == sceneId) sc.copy(isEnabled = !sc.isEnabled) else sc
                }
            )
        }
    }

    fun runScene(sceneId: String) {
        val scene = _uiState.value.snapshot.scenes.firstOrNull { it.id == sceneId } ?: return
        mutateSnapshot { snap ->
            val updatedDevices = snap.devices.map { dev ->
                val matchingAction = scene.actions.firstOrNull { it.deviceId == dev.id } ?: return@map dev
                val next = when (matchingAction.action.uppercase()) {
                    "ON" -> dev.copy(
                        isOn = true,
                        brightness = matchingAction.value.toIntOrNull() ?: dev.brightness,
                        lastUpdatedLabel = "Scene: ${scene.name}"
                    )
                    "OFF" -> dev.copy(
                        isOn = false,
                        hvacMode = if (dev.type == DeviceType.THERMOSTAT) HvacMode.OFF else dev.hvacMode,
                        lastUpdatedLabel = "Scene: ${scene.name}"
                    )
                    "DIM" -> dev.copy(
                        isOn = true,
                        brightness = matchingAction.value.toIntOrNull()?.coerceIn(10, 100) ?: 50,
                        lastUpdatedLabel = "Scene: ${scene.name}"
                    )
                    "LOCK" -> dev.copy(isLocked = true, lastUpdatedLabel = "Scene: ${scene.name}")
                    "SET_TEMP" -> dev.copy(
                        isOn = true,
                        hvacMode = HvacMode.COOL,
                        targetTemp = matchingAction.value.toFloatOrNull() ?: 22f,
                        lastUpdatedLabel = "Scene: ${scene.name}"
                    )
                    else -> dev
                }
                next.copy(powerWatts = estimatePowerWatts(next))
            }
            val updatedScenes = snap.scenes.map { sc ->
                if (sc.id == sceneId) sc.copy(lastRunLabel = "Today, ${nowShortTime()}") else sc
            }
            snap.copy(devices = updatedDevices, scenes = updatedScenes)
        }
        appendEvent(
            EventCategory.HOME,
            "Scene executed: ${scene.name}",
            "Applied ${scene.actions.size} automated action(s).",
            EventSeverity.SUCCESS
        )
        showBanner("Ran scene \"${scene.name}\"")
    }

    fun addScene(name: String, description: String, triggerType: TriggerType, triggerSummary: String, selectedDeviceIds: List<String>, turnOn: Boolean) {
        if (name.isBlank()) return
        val devices = _uiState.value.snapshot.devices
        val actions = selectedDeviceIds.mapNotNull { id ->
            val d = devices.firstOrNull { it.id == id } ?: return@mapNotNull null
            val cmd = when {
                d.type == DeviceType.LOCK -> "LOCK"
                turnOn -> "ON"
                else -> "OFF"
            }
            SceneAction(d.id, d.name, cmd)
        }
        val scene = AutomationScene(
            id = "scene_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            description = description.trim().ifBlank { "Custom user automation rule." },
            triggerType = triggerType,
            triggerSummary = triggerSummary.trim().ifBlank { triggerType.name },
            isEnabled = true,
            actions = actions,
            lastRunLabel = "Never"
        )
        mutateSnapshot { snap -> snap.copy(scenes = listOf(scene) + snap.scenes) }
        showBanner("Created scene \"${scene.name}\"")
    }

    fun deleteScene(sceneId: String) {
        mutateSnapshot { snap -> snap.copy(scenes = snap.scenes.filterNot { it.id == sceneId }) }
    }

    // --- Vera AI Assistant ---

    fun sendAiMessage(prompt: String, onSpeakReply: ((String) -> Unit)? = null) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val userMsg = ChatMessage(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            role = ChatRole.USER,
            text = clean,
            timestampLabel = nowShortTime()
        )
        mutateSnapshot { snap -> snap.copy(messages = snap.messages + userMsg) }
        _uiState.update { it.copy(isAiThinking = true) }

        val currentSnap = _uiState.value.snapshot
        viewModelScope.launch {
            val response = RemoteLlmEngine.respond(
                prompt = clean,
                settings = currentSnap.settings,
                devices = currentSnap.devices,
                scenes = currentSnap.scenes,
                reviews = currentSnap.reviews,
                businessName = currentSnap.profile.name
            )
            val badges = executeAiCommands(response.commands)
            val assistantMsg = ChatMessage(
                id = "msg_${UUID.randomUUID().toString().take(8)}",
                role = ChatRole.ASSISTANT,
                text = response.replyText,
                timestampLabel = nowShortTime(),
                executedActions = badges,
                providerLabel = response.providerLabel
            )
            mutateSnapshot { snap -> snap.copy(messages = snap.messages + assistantMsg) }
            _uiState.update { it.copy(isAiThinking = false) }
            if (currentSnap.settings.ttsEnabled) {
                onSpeakReply?.invoke(response.replyText)
            }
        }
    }

    private fun executeAiCommands(commands: List<VeraCommand>): List<String> {
        val badges = mutableListOf<String>()
        commands.forEach { cmd ->
            when (cmd) {
                is VeraCommand.ToggleDevice -> {
                    val d = _uiState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: return@forEach
                    if (d.isOn != cmd.turnOn) toggleDevice(cmd.deviceId)
                    badges.add("${d.name} → ${if (cmd.turnOn) "ON" else "OFF"}")
                }
                is VeraCommand.DimDevice -> {
                    setBrightness(cmd.deviceId, cmd.brightness)
                    badges.add("Dimmed → ${cmd.brightness}%")
                }
                is VeraCommand.SetLock -> {
                    val d = _uiState.value.snapshot.devices.firstOrNull { it.id == cmd.deviceId } ?: return@forEach
                    if (cmd.locked) {
                        applyLockState(cmd.deviceId, true)
                        badges.add("Locked ${d.name}")
                    } else {
                        requestLockToggle(d)
                        badges.add("Unlock requested (PIN check)")
                    }
                }
                is VeraCommand.SetThermostat -> {
                    setThermostat(cmd.deviceId, cmd.targetTemp, HvacMode.COOL)
                    badges.add("AC → ${"%.1f".format(cmd.targetTemp)}°C")
                }
                is VeraCommand.RunScene -> {
                    runScene(cmd.sceneId)
                    val s = _uiState.value.snapshot.scenes.firstOrNull { it.id == cmd.sceneId }
                    badges.add("Scene: ${s?.name ?: cmd.sceneId}")
                }
                is VeraCommand.CreateOfferPost -> {
                    createCampaignPost(cmd.title, cmd.caption, cmd.offerTag)
                    badges.add("Drafted Post: ${cmd.offerTag}")
                }
                VeraCommand.ArmSecurity -> {
                    mutateSnapshot { snap -> snap.copy(settings = snap.settings.copy(securityArmed = true)) }
                    badges.add("Security ARMED")
                }
            }
        }
        return badges
    }

    fun clearChat() {
        mutateSnapshot { snap ->
            snap.copy(messages = snap.messages.take(1))
        }
    }

    // --- Business Hub: Reviews, Inquiries, Studio, Profile ---

    fun regenerateReviewDraft(reviewId: String) {
        mutateSnapshot { snap ->
            snap.copy(
                reviews = snap.reviews.map { r ->
                    if (r.id == reviewId) {
                        r.copy(aiDraftReply = LocalIntentEngine.generateReviewReply(r, snap.profile.name))
                    } else r
                }
            )
        }
        showBanner("Refreshed AI draft reply")
    }

    fun updateReviewDraft(reviewId: String, draft: String) {
        mutateSnapshot { snap ->
            snap.copy(
                reviews = snap.reviews.map { r ->
                    if (r.id == reviewId) r.copy(aiDraftReply = draft) else r
                }
            )
        }
    }

    fun approveAndPostReview(reviewId: String) {
        var targetAuthor = ""
        mutateSnapshot { snap ->
            val updatedReviews = snap.reviews.map { r ->
                if (r.id == reviewId) {
                    targetAuthor = r.author
                    r.copy(
                        status = ReviewStatus.POSTED,
                        postedReply = r.aiDraftReply.ifBlank { LocalIntentEngine.generateReviewReply(r, snap.profile.name) }
                    )
                } else r
            }
            val pendingLeft = updatedReviews.count { it.status == ReviewStatus.PENDING }
            val updatedChecks = snap.profile.checks.map { chk ->
                if (chk.id == "chk_reviews") {
                    chk.copy(
                        completed = pendingLeft == 0,
                        detail = if (pendingLeft == 0) "100% review reply rate achieved!" else "$pendingLeft pending review(s) awaiting approval."
                    )
                } else chk
            }
            snap.copy(
                reviews = updatedReviews,
                profile = snap.profile.copy(checks = updatedChecks)
            )
        }
        appendEvent(EventCategory.BUSINESS, "Approved reply for $targetAuthor", "Review response published after manual approval.", EventSeverity.SUCCESS)
        showBanner("Reply approved & marked posted")
    }

    fun resolveInquiry(inquiryId: String) {
        mutateSnapshot { snap ->
            snap.copy(
                inquiries = snap.inquiries.map { inq ->
                    if (inq.id == inquiryId) inq.copy(resolved = true, needsEscalation = false) else inq
                }
            )
        }
        showBanner("Customer inquiry marked resolved")
    }

    fun toggleEscalateInquiry(inquiryId: String) {
        mutateSnapshot { snap ->
            snap.copy(
                inquiries = snap.inquiries.map { inq ->
                    if (inq.id == inquiryId) inq.copy(needsEscalation = !inq.needsEscalation) else inq
                }
            )
        }
    }

    fun createCampaignPost(title: String, caption: String, offerTag: String) {
        if (title.isBlank()) return
        val businessName = _uiState.value.snapshot.profile.name
        val finalCaption = caption.ifBlank { LocalIntentEngine.optimizeCaption(title, offerTag, businessName) }
        val post = CampaignPost(
            id = "post_${UUID.randomUUID().toString().take(8)}",
            title = title.trim(),
            caption = finalCaption.trim(),
            offerTag = offerTag.trim().ifBlank { "OFFER" },
            status = PostStatus.DRAFT,
            scheduledFor = "Draft"
        )
        mutateSnapshot { snap -> snap.copy(posts = listOf(post) + snap.posts) }
        showBanner("Saved draft post \"${post.title}\"")
    }

    fun updatePostAdjustments(postId: String, brightness: Float, contrast: Float, saturation: Float) {
        mutateSnapshot { snap ->
            snap.copy(
                posts = snap.posts.map { p ->
                    if (p.id == postId) {
                        p.copy(
                            brightnessAdjust = brightness,
                            contrastAdjust = contrast,
                            saturationAdjust = saturation
                        )
                    } else p
                }
            )
        }
    }

    fun updatePostPhoto(postId: String, photoUri: String) {
        mutateSnapshot { snap ->
            snap.copy(
                posts = snap.posts.map { p -> if (p.id == postId) p.copy(photoUri = photoUri) else p }
            )
        }
    }

    fun publishPost(postId: String) {
        mutateSnapshot { snap ->
            snap.copy(
                posts = snap.posts.map { p ->
                    if (p.id == postId) p.copy(status = PostStatus.PUBLISHED, scheduledFor = "Published ${nowShortTime()}") else p
                }
            )
        }
        appendEvent(EventCategory.BUSINESS, "Offer post published", "Content update ready across business profile channels.", EventSeverity.SUCCESS)
        showBanner("Post marked as published")
    }

    fun toggleOptimizationCheck(checkId: String) {
        mutateSnapshot { snap ->
            snap.copy(
                profile = snap.profile.copy(
                    checks = snap.profile.checks.map { chk ->
                        if (chk.id == checkId) chk.copy(completed = !chk.completed) else chk
                    }
                )
            )
        }
    }

    // --- Settings & Adapters ---

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        mutateSnapshot { snap -> snap.copy(settings = transform(snap.settings)) }
    }

    fun testAndSyncController() {
        val settings = _uiState.value.snapshot.settings
        _uiState.update { it.copy(isTestingConnection = true) }
        viewModelScope.launch {
            val controller = activeController(settings.controllerMode)
            val testRes = controller.testConnection(settings)
            if (testRes.ok && settings.controllerMode != ControllerMode.SIMULATED) {
                val syncRes = controller.fetchDevices(settings)
                if (syncRes.ok && !syncRes.data.isNullOrEmpty()) {
                    mutateSnapshot { snap -> snap.copy(devices = syncRes.data) }
                }
            }
            _uiState.update {
                it.copy(isTestingConnection = false, statusBanner = testRes.message)
            }
        }
    }

    fun selectAiProvider(provider: AiProvider) {
        updateSettings { s ->
            s.copy(
                aiProvider = provider,
                aiBaseUrl = provider.defaultBaseUrl,
                aiModel = provider.defaultModel
            )
        }
    }

    fun generateBackupExport() {
        val jsonText = store.exportPrettyJson(_uiState.value.snapshot)
        _uiState.update { it.copy(exportedJsonPreview = jsonText) }
    }

    fun dismissBackupExport() {
        _uiState.update { it.copy(exportedJsonPreview = null) }
    }

    fun resetDemoData() {
        val fresh = store.reset()
        _uiState.update { VeraUiState(snapshot = fresh, statusBanner = "Demo data restored.") }
    }

    private fun nowShortTime(): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
}
