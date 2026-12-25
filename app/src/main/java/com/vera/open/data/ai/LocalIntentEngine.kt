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
    data class GenerateVideo(val prompt: String) : VeraCommand
    data class SetFlashlight(val enabled: Boolean) : VeraCommand
    data class AdjustVolume(val increase: Boolean) : VeraCommand
    data class OpenApp(val appKey: String) : VeraCommand
    data class SearchYouTube(val query: String) : VeraCommand
    data class SearchWeb(val query: String) : VeraCommand
    data class SetAlarm(val hour: Int, val minute: Int) : VeraCommand
}

data class AiEngineResponse(
    val replyText: String,
    val commands: List<VeraCommand> = emptyList(),
    val providerLabel: String = "Vera Local AI"
)

/**
 * Offline bilingual (English + Tamil/Tanglish) command & intent engine tuned for
 * concise, fluent, Jarvis-style spoken responses and immediate hands-free execution.
 */
object LocalIntentEngine {

    private val numberRegex = Regex("(\\d{1,3}(?:\\.\\d)?)")
    private val timeRegex = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE)

    fun process(
        prompt: String,
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        reviews: List<CustomerReview>,
        businessName: String
    ): AiEngineResponse {
        val text = prompt.trim()
        val lower = text.lowercase()

        // 0. Realistic AI Video Generation (English + Tamil/Tanglish)
        if (lower.contains("video") || lower.contains("வீடியோ") || lower.contains("reel") || lower.contains("movie") || lower.contains("film")) {
            val cleanedPrompt = text
                .replace(
                    Regex("(?i)\\b(generate|create|make|produce|render|show|me|a|an|free|realistic|cinematic|ai|video|reel|of|about|please|for)\\b"),
                    " "
                )
                .replace(Regex("(வீடியோ|உருவாக்கு|பண்ணு|கிரியேட்|ரியலிஸ்டிக்)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "dramatic cinematic sunset over coastal city realistic 4k" }
            return AiEngineResponse(
                replyText = "On it. Generating your realistic cinematic video now.",
                commands = listOf(VeraCommand.GenerateVideo(cleanedPrompt))
            )
        }

        // 1. Flashlight / Torch control on phone
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("டார்ச்")) {
            val turnOff = hasOffKeyword(lower)
            return AiEngineResponse(
                replyText = if (turnOff) "Flashlight off." else "Flashlight on.",
                commands = listOf(VeraCommand.SetFlashlight(!turnOff))
            )
        }

        // 2. Volume control
        if (lower.contains("volume") || lower.contains("sound") || lower.contains("சத்தம்")) {
            val down = lower.contains("down") || lower.contains("low") || lower.contains("reduce") || lower.contains("quiet") || lower.contains("குறை")
            return AiEngineResponse(
                replyText = if (down) "Lowering volume." else "Raising volume.",
                commands = listOf(VeraCommand.AdjustVolume(increase = !down))
            )
        }

        // 3. Alarm
        if (lower.contains("alarm") || lower.contains("அலாரம்")) {
            val match = timeRegex.find(lower)
            var hour = match?.groupValues?.get(1)?.toIntOrNull() ?: 7
            val minute = match?.groupValues?.get(2)?.toIntOrNull() ?: 0
            val ampm = match?.groupValues?.get(3)?.lowercase().orEmpty()
            if (ampm == "pm" && hour < 12) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            return AiEngineResponse(
                replyText = "Alarm set for $hour:${minute.toString().padStart(2, '0')}.",
                commands = listOf(VeraCommand.SetAlarm(hour, minute))
            )
        }

        // 4. YouTube search or open app
        if (lower.contains("youtube") && (lower.contains("play") || lower.contains("search") || lower.contains("find"))) {
            val query = text.replace(Regex("(?i)(open|youtube|play|search|find|on|for|in)"), " ").trim().ifBlank { "music" }
            return AiEngineResponse(
                replyText = "Playing $query on YouTube.",
                commands = listOf(VeraCommand.SearchYouTube(query))
            )
        }
        val appKeywords = mapOf(
            "youtube" to "youtube",
            "whatsapp" to "whatsapp",
            "maps" to "maps",
            "instagram" to "instagram",
            "spotify" to "spotify",
            "camera" to "camera",
            "கேமரா" to "camera",
            "settings" to "settings",
            "dialer" to "dialer"
        )
        if (lower.contains("open") || lower.contains("launch") || lower.contains("திற")) {
            val matched = appKeywords.entries.firstOrNull { (k, _) -> lower.contains(k) }
            if (matched != null) {
                return AiEngineResponse(
                    replyText = "Opening ${matched.value}.",
                    commands = listOf(VeraCommand.OpenApp(matched.value))
                )
            }
        }

        // 5. Scene commands
        if (lower.contains("closing") || lower.contains("lockdown") || lower.contains("மூடு") || lower.contains("shop close")) {
            val scene = scenes.firstOrNull { it.name.contains("closing", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Closing lockdown engaged. Lights off, doors locked, security armed.",
                    commands = listOf(VeraCommand.RunScene(scene.id), VeraCommand.ArmSecurity)
                )
            }
        }
        if (lower.contains("morning") || lower.contains("open shop") || lower.contains("open store") || lower.contains("காலை")) {
            val scene = scenes.firstOrNull { it.name.contains("morning", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Good morning. Showroom lights and climate are online.",
                    commands = listOf(VeraCommand.RunScene(scene.id))
                )
            }
        }
        if (lower.contains("energy") || lower.contains("save power") || lower.contains("மின்சாரம்")) {
            val scene = scenes.firstOrNull { it.name.contains("energy", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Energy saver active.",
                    commands = listOf(VeraCommand.RunScene(scene.id))
                )
            }
        }
        if (lower.contains("evening") || lower.contains("welcome home") || lower.contains("மாலை")) {
            val scene = scenes.firstOrNull { it.name.contains("evening", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = "Welcome home. Setting evening ambience.",
                    commands = listOf(VeraCommand.RunScene(scene.id))
                )
            }
        }

        // 6. Lock / Security commands
        if (lower.contains("unlock") || (lower.contains("திற") && (lower.contains("door") || lower.contains("கதவு") || lower.contains("lock")))) {
            val lock = findMatchingDevice(lower, devices, DeviceType.LOCK)
            if (lock != null) {
                return AiEngineResponse(
                    replyText = "Unlocking ${lock.name}.",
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
                    replyText = "All doors locked. Security armed.",
                    commands = toLock.map { VeraCommand.SetLock(it.id, locked = true) } + VeraCommand.ArmSecurity
                )
            }
        }

        // 7. Thermostat / AC temperature commands
        if (lower.contains("ac") || lower.contains("thermostat") || lower.contains("temp") || lower.contains("cool") || lower.contains("ஏசி")) {
            val ac = findMatchingDevice(lower, devices, DeviceType.THERMOSTAT)
            if (ac != null) {
                if (hasOffKeyword(lower)) {
                    return AiEngineResponse(
                        replyText = "Air conditioning off.",
                        commands = listOf(VeraCommand.ToggleDevice(ac.id, false))
                    )
                }
                val parsedTemp = numberRegex.find(lower)?.value?.toFloatOrNull()?.coerceIn(16f, 30f)
                return if (parsedTemp != null) {
                    AiEngineResponse(
                        replyText = "Setting climate to ${"%.0f".format(parsedTemp)} degrees.",
                        commands = listOf(
                            VeraCommand.ToggleDevice(ac.id, true),
                            VeraCommand.SetThermostat(ac.id, parsedTemp)
                        )
                    )
                } else {
                    AiEngineResponse(
                        replyText = "Currently ${"%.0f".format(ac.currentTemp)} degrees, target ${"%.0f".format(ac.targetTemp)}."
                    )
                }
            }
        }

        // 8. Lighting / Dimming commands (English + Tamil)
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
                        replyText = "Dimming lights to $pct percent.",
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
                    replyText = if (targetState) "Lights on." else "Lights off.",
                    commands = matchedLights.map { VeraCommand.ToggleDevice(it.id, targetState) }
                )
            }
        }

        // 9. Business: Review reply summary (never auto-posts)
        if (lower.contains("review") || lower.contains("reply") || lower.contains("ரிவ்யூ")) {
            val pending = reviews.filter { it.status == ReviewStatus.PENDING }
            return if (pending.isEmpty()) {
                AiEngineResponse("All reviews are answered.")
            } else {
                val top = pending.first()
                AiEngineResponse("You have ${pending.size} pending reviews. Top draft for ${top.author}: ${top.aiDraftReply}")
            }
        }

        // 10. Business: Offer post creation
        if (lower.contains("offer") || lower.contains("post") || lower.contains("promo") || lower.contains("ஆஃபர்")) {
            val discount = numberRegex.find(lower)?.value?.let { "$it% OFF" } ?: "WEEKEND DEAL"
            val title = "Fresh $discount at $businessName"
            val caption = "Limited-time $discount on favorites at $businessName!"
            return AiEngineResponse(
                replyText = "Offer draft created for $discount.",
                commands = listOf(VeraCommand.CreateOfferPost(title, caption, discount))
            )
        }

        // 11. Web Search
        if (lower.contains("search") || lower.contains("google") || lower.contains("who is") || lower.contains("what is")) {
            val q = text.replace(Regex("(?i)(search|google|for)"), " ").trim()
            if (q.isNotBlank()) {
                return AiEngineResponse(
                    replyText = "Searching for $q.",
                    commands = listOf(VeraCommand.SearchWeb(q))
                )
            }
        }

        // 12. Conversational greeting & status
        if (lower.contains("hi") || lower.contains("hello") || lower.contains("vanakkam") || lower.contains("hey vera") || lower.contains("வணக்கம்")) {
            return AiEngineResponse(
                if (text.any { it in '\u0B80'..'\u0BFF' }) "வணக்கம். நான் வேரா, தயாராக இருக்கிறேன்."
                else "Ready whenever you are."
            )
        }

        if (lower.contains("status") || lower.contains("energy") || lower.contains("power") || lower.contains("camera")) {
            val activeCount = devices.count { it.isOn }
            val totalWatts = devices.sumOf { it.powerWatts }
            return AiEngineResponse("$activeCount systems active, drawing $totalWatts watts. Security nominal.")
        }

        return AiEngineResponse(
            "Standing by. Say a command, or ask me to generate a realistic video."
        )
    }

    fun generateReviewReply(review: CustomerReview, businessName: String): String = when {
        review.rating >= 5 -> "Thank you so much, ${review.author}! We look forward to seeing you again at $businessName."
        review.rating == 4 -> "Thanks for visiting $businessName, ${review.author}! We appreciate your feedback."
        else -> "We're sorry for the inconvenience, ${review.author}. Please reach out so our team can make it right."
    }

    fun optimizeCaption(title: String, offerTag: String, businessName: String): String =
        "$title — ${offerTag.ifBlank { "LIMITED OFFER" }} at $businessName!"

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
