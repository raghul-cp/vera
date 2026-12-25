package com.vera.open.data.ai

import com.vera.open.data.model.AutomationScene
import com.vera.open.data.model.CustomerReview
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.ReviewStatus
import com.vera.open.data.model.SmartDevice

sealed interface VeraCommand {
    data class ToggleDevice(val deviceId: String, val turnOn: Boolean) : VeraCommand
    data class DimDevice(val deviceId: String, val brightness: Int) : VeraCommand
    data class SetLock(val deviceId: String, val locked: Boolean) : VeraCommand
    data class SetThermostat(val deviceId: String, val targetTemp: Float) : VeraCommand
    data class RunScene(val sceneId: String) : VeraCommand
    data class CreateOfferPost(val title: String, val caption: String, val offerTag: String) : VeraCommand
    data object ArmSecurity : VeraCommand
}

data class AiEngineResponse(
    val replyText: String,
    val commands: List<VeraCommand> = emptyList(),
    val providerLabel: String = "Vera Local AI"
)

/**
 * Fully offline bilingual (English + Tamil/Tanglish) intent parser so Vera works
 * immediately out of the box with zero API keys or internet access.
 */
object LocalIntentEngine {

    private val numberRegex = Regex("(\\d{1,3}(?:\\.\\d)?)")

    fun process(
        prompt: String,
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        reviews: List<CustomerReview>,
        businessName: String
    ): AiEngineResponse {
        val text = prompt.trim()
        val lower = text.lowercase()

        // 1. Scene commands
        if (lower.contains("closing") || lower.contains("lockdown") || lower.contains("மூடு") || lower.contains("shop close")) {
            val scene = scenes.firstOrNull { it.name.contains("closing", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Running \"${scene.name}\" — switching off idle lights, locking entrances, and securing the store.",
                    commands = listOf(VeraCommand.RunScene(scene.id), VeraCommand.ArmSecurity)
                )
            }
        }
        if (lower.contains("morning") || lower.contains("open shop") || lower.contains("open store") || lower.contains("காலை")) {
            val scene = scenes.firstOrNull { it.name.contains("morning", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Running \"${scene.name}\" — powering up showroom lighting, glow signage, and comfortable cooling.",
                    commands = listOf(VeraCommand.RunScene(scene.id))
                )
            }
        }
        if (lower.contains("energy") || lower.contains("save power") || lower.contains("மின்சாரம்")) {
            val scene = scenes.firstOrNull { it.name.contains("energy", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Activated \"${scene.name}\" to dim lights and raise thermostat target for lower power draw.",
                    commands = listOf(VeraCommand.RunScene(scene.id))
                )
            }
        }
        if (lower.contains("evening") || lower.contains("welcome home") || lower.contains("மாலை")) {
            val scene = scenes.firstOrNull { it.name.contains("evening", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Running \"${scene.name}\" — setting cozy living room lamps and home climate.",
                    commands = listOf(VeraCommand.RunScene(scene.id))
                )
            }
        }

        // 2. Lock / Security commands
        if (lower.contains("unlock") || lower.contains("திற") && (lower.contains("door") || lower.contains("கதவு") || lower.contains("lock"))) {
            val lock = findMatchingDevice(lower, devices, DeviceType.LOCK)
            if (lock != null) {
                return AiEngineResponse(
                    replyText = "For security, unlocking \"${lock.name}\" requires your confirmation if PIN protection is enabled. Requesting unlock now.",
                    commands = listOf(VeraCommand.SetLock(lock.id, locked = false))
                )
            }
        }
        if (lower.contains("lock") || lower.contains("பூட்டு") || lower.contains("arm")) {
            val locks = devices.filter { it.type == DeviceType.LOCK }
            val targetLock = findMatchingDevice(lower, devices, DeviceType.LOCK)
            val toLock = if (lower.contains("all") || targetLock == null) locks else listOf(targetLock)
            if (toLock.isNotEmpty()) {
                return AiEngineResponse(
                    replyText = "Locked ${toLock.joinToString { it.name }} and armed security monitoring.",
                    commands = toLock.map { VeraCommand.SetLock(it.id, locked = true) } + VeraCommand.ArmSecurity
                )
            }
        }

        // 3. Thermostat / AC temperature commands
        if (lower.contains("ac") || lower.contains("thermostat") || lower.contains("temp") || lower.contains("cool") || lower.contains("ஏசி")) {
            val ac = findMatchingDevice(lower, devices, DeviceType.THERMOSTAT)
            if (ac != null) {
                val turnOff = hasOffKeyword(lower)
                if (turnOff) {
                    return AiEngineResponse(
                        replyText = "Switched off ${ac.name}.",
                        commands = listOf(VeraCommand.ToggleDevice(ac.id, false))
                    )
                }
                val parsedTemp = numberRegex.find(lower)?.value?.toFloatOrNull()?.coerceIn(16f, 30f)
                return if (parsedTemp != null) {
                    AiEngineResponse(
                        replyText = "Set ${ac.name} target temperature to ${"%.1f".format(parsedTemp)}°C.",
                        commands = listOf(
                            VeraCommand.ToggleDevice(ac.id, true),
                            VeraCommand.SetThermostat(ac.id, parsedTemp)
                        )
                    )
                } else {
                    AiEngineResponse(
                        replyText = "${ac.name} is currently at ${ac.currentTemp}°C (target ${ac.targetTemp}°C). Say e.g. \"Set AC to 22°C\" to adjust."
                    )
                }
            }
        }

        // 4. Lighting / Dimming commands (English + Tamil)
        if (lower.contains("light") || lower.contains("lamp") || lower.contains("dim") ||
            lower.contains("விளக்கு") || lower.contains("லைட்")
        ) {
            val matchedLights = devices.filter { it.type == DeviceType.LIGHT }.let { lights ->
                val specific = findMatchingDevice(lower, lights, DeviceType.LIGHT)
                when {
                    lower.contains("all") || lower.contains("எல்லா") -> lights
                    specific != null && (lower.contains(specific.room.lowercase()) || specific.name.lowercase().split(" ").any { it.length > 3 && lower.contains(it) }) ->
                        listOf(specific)
                    else -> lights.take(1)
                }
            }
            if (matchedLights.isNotEmpty()) {
                val pct = if (lower.contains("dim") || lower.contains("%")) {
                    numberRegex.find(lower)?.value?.toIntOrNull()?.coerceIn(10, 100)
                } else null
                if (pct != null) {
                    return AiEngineResponse(
                        replyText = "Dimmed ${matchedLights.joinToString { it.name }} to $pct%.",
                        commands = matchedLights.map { VeraCommand.DimDevice(it.id, pct) }
                    )
                }
                val turnOff = hasOffKeyword(lower)
                val turnOn = hasOnKeyword(lower)
                val targetState = when {
                    turnOff -> false
                    turnOn -> true
                    else -> !matchedLights.first().isOn
                }
                return AiEngineResponse(
                    replyText = "Turned ${if (targetState) "ON" else "OFF"} ${matchedLights.joinToString { it.name }}.",
                    commands = matchedLights.map { VeraCommand.ToggleDevice(it.id, targetState) }
                )
            }
        }

        // 5. Business: Review reply drafting
        if (lower.contains("review") || lower.contains("reply") || lower.contains("ரிவ்யூ")) {
            val pending = reviews.filter { it.status == ReviewStatus.PENDING }
            if (pending.isEmpty()) {
                return AiEngineResponse("Great news — all customer reviews have been answered! Your reply rate is 100%.")
            }
            val top = pending.first()
            return AiEngineResponse(
                replyText = "You have ${pending.size} pending review(s). Here's the top draft for ${top.author} (${top.rating}★):\n\n\"${top.aiDraftReply}\"\n\nOpen Business → Reviews to edit, approve, and post (Vera never posts without your approval)."
            )
        }

        // 6. Business: Create offer / promotional post
        if (lower.contains("offer") || lower.contains("post") || lower.contains("promo") || lower.contains("caption") || lower.contains("ஆஃபர்")) {
            val discount = numberRegex.find(lower)?.value?.let { "$it% OFF" } ?: "WEEKEND DEAL"
            val title = "Fresh $discount at $businessName"
            val caption = "Limited-time $discount on customer favorites at $businessName! Visit us today or message for fast pickup & UPI checkout."
            return AiEngineResponse(
                replyText = "I drafted a new offer post in Business → Studio:\n\n\"$caption\"\n\nYou can enhance your photo lighting/contrast and schedule it anytime.",
                commands = listOf(VeraCommand.CreateOfferPost(title, caption, discount))
            )
        }

        // 7. Energy / Status / Cameras summary
        if (lower.contains("energy") || lower.contains("power") || lower.contains("watt") || lower.contains("status") || lower.contains("camera")) {
            val activeCount = devices.count { it.isOn }
            val totalWatts = devices.sumOf { it.powerWatts }
            val motionCams = devices.filter { it.type == DeviceType.CAMERA && it.motionDetected }
            val motionNote = if (motionCams.isNotEmpty()) {
                " Motion alert active on: ${motionCams.joinToString { it.name }}."
            } else {
                " No active motion alerts."
            }
            return AiEngineResponse(
                replyText = "Live status: $activeCount/${devices.size} devices active drawing ~$totalWatts W.$motionNote Open Home to inspect individual controls or Business → Insights for trends."
            )
        }

        // Default helpful response
        return AiEngineResponse(
            replyText = "I heard: \"$text\". In offline mode I can instantly control lights, locks, AC, and scenes (English & Tamil), check status, summarize pending reviews, or draft offer posts. Add an OpenAI, Claude, Gemini, or Ollama endpoint in Settings for open-ended reasoning!"
        )
    }

    fun generateReviewReply(review: CustomerReview, businessName: String): String {
        return when {
            review.rating >= 5 ->
                "Thank you so much, ${review.author}! We're thrilled you had a great experience at $businessName and look forward to seeing you again soon!"
            review.rating == 4 ->
                "Thank you for visiting $businessName and sharing your kind rating, ${review.author}! We truly appreciate your feedback and keep improving every week."
            review.rating == 3 ->
                "Thanks for your honest feedback, ${review.author}. We'd love to make your next visit to $businessName a 5-star experience — please feel free to share what we can improve."
            else ->
                "We're sincerely sorry for the inconvenience, ${review.author}. At $businessName we take this seriously — please reach out directly so our team can make it right right away."
        }
    }

    fun optimizeCaption(title: String, offerTag: String, businessName: String): String {
        val tag = offerTag.ifBlank { "LIMITED OFFER" }
        return "$title — $tag at $businessName! Open today with friendly service, instant UPI billing & easy pickup. Tap to message or visit us now!"
    }

    private fun findMatchingDevice(lower: String, devices: List<SmartDevice>, type: DeviceType): SmartDevice? {
        val candidates = devices.filter { it.type == type }
        return candidates.firstOrNull { lower.contains(it.room.lowercase()) }
            ?: candidates.firstOrNull { dev ->
                dev.name.lowercase().split(" ").any { word -> word.length >= 4 && lower.contains(word) }
            }
            ?: candidates.firstOrNull()
    }

    private fun hasOffKeyword(lower: String): Boolean =
        lower.contains("off") || lower.contains("stop") || lower.contains("close") ||
            lower.contains("ஆஃப்") || lower.contains("அணை") || lower.contains("நிறுத்து")

    private fun hasOnKeyword(lower: String): Boolean =
        lower.contains(" on") || lower.startsWith("on ") || lower.contains("turn on") ||
            lower.contains("ஆன்") || lower.contains("போடு") || lower.contains("open")
}
