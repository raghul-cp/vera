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
    data class GenerateVideo(val prompt: String, val durationMinutes: Int = 1) : VeraCommand
    data class SetFlashlight(val enabled: Boolean) : VeraCommand
    data class AdjustVolume(val increase: Boolean) : VeraCommand
    data class SetMute(val muted: Boolean) : VeraCommand
    data class MediaControl(val action: String) : VeraCommand
    data class OpenApp(val appKey: String) : VeraCommand
    data class SearchYouTube(val query: String) : VeraCommand
    data class SearchWeb(val query: String) : VeraCommand
    data class SetAlarm(val hour: Int, val minute: Int) : VeraCommand
    data class SetTimer(val seconds: Int) : VeraCommand
    data class DialNumber(val number: String) : VeraCommand
    data class SendWhatsApp(val text: String) : VeraCommand
    data class NavAction(val key: String) : VeraCommand
    data class ScrollAction(val direction: String) : VeraCommand
    data class TapText(val label: String) : VeraCommand
    data object ReadScreen : VeraCommand
    data object QueryBattery : VeraCommand
    data object QueryTime : VeraCommand
    data object QueryDate : VeraCommand
    data class RememberNote(val text: String) : VeraCommand
    data class ForgetNote(val query: String) : VeraCommand
    data object ListMemories : VeraCommand
    data class AnalyzeStock(val symbol: String) : VeraCommand
    data class AnalyzeCreatorViews(val platform: String) : VeraCommand
    data class GeneratePoster(val title: String, val badge: String) : VeraCommand
}

data class AiEngineResponse(
    val replyText: String,
    val commands: List<VeraCommand> = emptyList(),
    val providerLabel: String = "Vera AI",
    val isAuthoritativeLocalReply: Boolean = false,
    val requiresVoiceApproval: Boolean = false,
    val approvalQuestion: String = ""
)

/**
 * Full-capability bilingual (English + Tamil/Tanglish) Tony Stark JARVIS intent engine.
 * Supports multi-step chaining, voice-only approval prompts for sensitive actions,
 * persistent voice memory, live ETF/stock signals, phone + Accessibility actions,
 * smart home control, and free realistic video generation.
 */
object LocalIntentEngine {

    private val numberRegex = Regex("(\\d{1,3}(?:\\.\\d)?)")
    private val phoneNumberRegex = Regex("(\\+?\\d[\\d\\s\\-]{6,14}\\d)")
    private val timeRegex = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE)

    fun isTamil(text: String): Boolean = text.any { it in '\u0B80'..'\u0BFF' }

    fun isApprovalYes(text: String): Boolean {
        val l = text.trim().lowercase()
        val yesWords = listOf(
            "yes", "yeah", "yep", "sure", "ok", "okay", "do it", "confirm", "approved",
            "go ahead", "proceed", "affirmative", "definitely",
            "ஆமா", "ஆம்", "சரி", "பண்ணு", "செய்", "ஓகே", "aam", "aama", "sari", "pannu"
        )
        return yesWords.any { l == it || l.startsWith("$it ") || l.contains(" $it") }
    }

    fun isApprovalNo(text: String): Boolean {
        val l = text.trim().lowercase()
        val noWords = listOf(
            "no", "nope", "cancel", "stop", "don't", "do not", "abort", "never", "wait", "skip",
            "வேண்டாம்", "வேணாம்", "நிறுத்து", "கேன்சல்", "இல்லை", "vena", "vendam", "illa", "niruthu"
        )
        return noWords.any { l == it || l.startsWith("$it ") || l.contains(" $it") }
    }

    fun process(
        prompt: String,
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        reviews: List<CustomerReview>,
        businessName: String
    ): AiEngineResponse {
        val raw = prompt.trim()
        if (raw.isEmpty()) return AiEngineResponse("Listening, boss.", isAuthoritativeLocalReply = true)

        // Multi-step chaining: e.g. "Turn on flashlight and open YouTube"
        val parts = raw.split(Regex("(?i)\\s+(?:and then|then|and|மற்றும்|அப்புறம்)\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size > 1 && parts.size <= 3) {
            val subResults = parts.map { processSingle(it, devices, scenes, reviews, businessName) }
            val actionCount = subResults.count { it.commands.isNotEmpty() }
            if (actionCount >= 2) {
                val combinedCommands = subResults.flatMap { it.commands }
                val needsApproval = subResults.any { it.requiresVoiceApproval }
                val tamil = isTamil(raw)
                return AiEngineResponse(
                    replyText = if (tamil) "சரி பாஸ், எல்லா டாஸ்க்கையும் உடனே பண்றேன்." else "Right away, boss. Executing all ${combinedCommands.size} steps.",
                    commands = combinedCommands,
                    isAuthoritativeLocalReply = true,
                    requiresVoiceApproval = needsApproval,
                    approvalQuestion = if (needsApproval) {
                        if (tamil) "பாஸ், இந்த sensitive டாஸ்க்கையும் சேர்த்து பண்ணட்டுமா?" else "Boss, confirm I should run those sensitive steps now?"
                    } else ""
                )
            }
        }

        return processSingle(raw, devices, scenes, reviews, businessName)
    }

    private fun processSingle(
        text: String,
        devices: List<SmartDevice>,
        scenes: List<AutomationScene>,
        reviews: List<CustomerReview>,
        businessName: String
    ): AiEngineResponse {
        val lower = text.lowercase()
        val tamil = isTamil(text)

        // 0. Memory commands (Remember / Recall / Forget)
        if (lower.startsWith("remember ") || lower.startsWith("note that ") || lower.contains("ஞாபகம் வச்சுக்கோ")) {
            val note = text.replace(Regex("(?i)^(remember(?: that)?|note that)\\s+"), "")
                .replace("ஞாபகம் வச்சுக்கோ", "").trim()
            if (note.isNotBlank()) {
                return AiEngineResponse(
                    replyText = if (tamil) "சரி பாஸ், ஞாபகம் வச்சுக்கிட்டேன்." else "Got it, boss. Saved to memory.",
                    commands = listOf(VeraCommand.RememberNote(note)),
                    isAuthoritativeLocalReply = true
                )
            }
        }
        if (lower.contains("what do you remember") || lower.contains("my memories") || lower.contains("list memory") || lower.contains("என்ன ஞாபகம்")) {
            return AiEngineResponse(
                replyText = if (tamil) "உங்க மெமரி செக் பண்றேன் பாஸ்." else "Checking your saved memory, boss.",
                commands = listOf(VeraCommand.ListMemories),
                isAuthoritativeLocalReply = true
            )
        }
        if (lower.startsWith("forget ")) {
            val what = text.removePrefix("forget").removePrefix("Forget").trim()
            if (what.isNotBlank()) {
                val isAll = what.lowercase() in listOf("all", "everything")
                return AiEngineResponse(
                    replyText = "Okay boss, removing that from memory.",
                    commands = listOf(VeraCommand.ForgetNote(what)),
                    isAuthoritativeLocalReply = true,
                    requiresVoiceApproval = isAll,
                    approvalQuestion = if (isAll) "Boss, should I wipe all saved memories?" else ""
                )
            }
        }

        // 1. Live Stock / ETF Signals (from raghul-cp/trading-ai-agent!)
        if (lower.contains("stock") || lower.contains("etf") || lower.contains("signal") ||
            lower.contains("price of") || lower.contains("nifty") || lower.contains("reliance") ||
            lower.contains("bitcoin") || lower.contains("btc") || lower.contains("aapl") ||
            lower.contains("tsla") || lower.contains("nvda") || lower.contains("tcs") || lower.contains("infy")
        ) {
            val cleanedSymbol = text
                .replace(Regex("(?i)\\b(check|analyze|analyse|signal|for|stock|etf|price|of|how|is|today|please|boss|vera|tell|me|the)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "NIFTYBEES" }
            return AiEngineResponse(
                replyText = if (tamil) "சரி பாஸ், மார்க்கெட் சிக்னல் உடனே செக் பண்றேன்." else "Checking live market signal for $cleanedSymbol, boss.",
                commands = listOf(VeraCommand.AnalyzeStock(cleanedSymbol)),
                isAuthoritativeLocalReply = true
            )
        }

        // 1b. YouTube / Instagram low views growth diagnostic (Tamil-first!)
        if (Regex("(?i)\\b(views|reach|viral|hashtag|hashtags)\\b").containsMatchIn(lower) ||
            lower.contains("வியூஸ்") || lower.contains("ரீச்") || lower.contains("வைரல்") || lower.contains("ஹேஷ்டேக்")
        ) {
            val platform = if (lower.contains("insta") || lower.contains("reel") || lower.contains("இன்ஸ்டா")) "instagram" else "youtube"
            return AiEngineResponse(
                replyText = if (platform == "instagram") "சரி பாஸ், Instagram ரீச் அனலைஸ் பண்றேன்." else "சரி பாஸ், YouTube வியூஸ் அனலைஸ் பண்றேன்.",
                commands = listOf(VeraCommand.AnalyzeCreatorViews(platform)),
                isAuthoritativeLocalReply = true
            )
        }

        // 2. Free Long-Form Story / Script -> Realistic MP4 Video Generation (1 to 10 min!)
        if (lower.contains("video") || lower.contains("வீடியோ") || lower.contains("reel") || lower.contains("movie") ||
            lower.contains("film") || lower.contains("story") || lower.contains("script") ||
            lower.contains("ஸ்டோரி") || lower.contains("ஸ்கிரிப்ட்") || lower.contains("கதை")
        ) {
            val durMatch = Regex("(\\d{1,2})\\s*(?:min|mins|minute|minutes|நிமிட|மினிட்ஸ்|மினிட்)", RegexOption.IGNORE_CASE).find(text)
            val minutes = durMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 10) ?: 1
            val cleanedPrompt = text
                .replace(Regex("(\\d{1,2})\\s*(?:min|mins|minute|minutes|நிமிட|மினிட்ஸ்|மினிட்)", RegexOption.IGNORE_CASE), " ")
                .replace(
                    Regex("(?i)\\b(generate|create|make|produce|render|show|me|a|an|free|realistic|cinematic|ai|video|reel|story|script|of|about|please|for)\\b"),
                    " "
                )
                .replace(Regex("(வீடியோ|உருவாக்கு|பண்ணு|கிரியேட்|ரியலிஸ்டிக்|ஸ்டோரி|ஸ்கிரிப்ட்|கதை|எடு)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "dramatic cinematic sunset over coastal city realistic 4k" }
            return AiEngineResponse(
                replyText = if (tamil) "சரி பாஸ், $minutes நிமிட ஸ்டோரி ஸ்கிரிப்ட் எடுத்து ரியல் MP4 வீடியோ உருவாக்குறேன்."
                else "Right away, boss. Writing a $minutes minute script and encoding your MP4 video now.",
                commands = listOf(VeraCommand.GenerateVideo(cleanedPrompt, minutes)),
                isAuthoritativeLocalReply = true
            )
        }

        // 3. Accessibility Service Screen Actions (from raghul-cp/jarvis capabilities!)
        when {
            lower == "go home" || lower == "home screen" || lower.contains("ஹோம் போ") ->
                return navReply("home", if (tamil) "ஹோம் ஸ்கிரீன் போறேன் பாஸ்." else "Heading home, boss.")
            lower == "go back" || lower == "back" || lower.contains("பின்னாடி போ") ->
                return navReply("back", if (tamil) "பின்னாடி போறேன் பாஸ்." else "Going back, boss.")
            lower.contains("recents") || lower.contains("recent apps") ->
                return navReply("recents", "Opening recent apps, boss.")
            lower.contains("notifications") || lower.contains("நோட்டிபிகேஷன்") ->
                return navReply("notifications", "Pulling down notifications, boss.")
            lower.contains("quick settings") ->
                return navReply("quick_settings", "Opening quick settings, boss.")
            lower.contains("screenshot") || lower.contains("ஸ்கிரீன்ஷாட்") ->
                return navReply("screenshot", if (tamil) "ஸ்கிரீன்ஷாட் எடுக்கிறேன் பாஸ்." else "Taking a screenshot, boss.")
            lower.contains("lock screen") || lower.contains("lock phone") ->
                return AiEngineResponse(
                    replyText = "Locking your screen, boss.",
                    commands = listOf(VeraCommand.NavAction("lock")),
                    isAuthoritativeLocalReply = true,
                    requiresVoiceApproval = true,
                    approvalQuestion = "Boss, should I lock your phone screen now?"
                )
            lower.contains("read screen") || lower.contains("what's on my screen") || lower.contains("what is on screen") ->
                return AiEngineResponse(
                    replyText = "Scanning the screen, boss.",
                    commands = listOf(VeraCommand.ReadScreen),
                    isAuthoritativeLocalReply = true
                )
            lower.contains("scroll down") ->
                return AiEngineResponse("Scrolling down, boss.", listOf(VeraCommand.ScrollAction("down")), isAuthoritativeLocalReply = true)
            lower.contains("scroll up") ->
                return AiEngineResponse("Scrolling up, boss.", listOf(VeraCommand.ScrollAction("up")), isAuthoritativeLocalReply = true)
            lower.contains("scroll left") ->
                return AiEngineResponse("Scrolling left, boss.", listOf(VeraCommand.ScrollAction("left")), isAuthoritativeLocalReply = true)
            lower.contains("scroll right") ->
                return AiEngineResponse("Scrolling right, boss.", listOf(VeraCommand.ScrollAction("right")), isAuthoritativeLocalReply = true)
            lower.startsWith("tap ") || lower.startsWith("click ") -> {
                val target = text.replace(Regex("(?i)^(tap|click)\\s+"), "").trim()
                if (target.isNotBlank()) {
                    return AiEngineResponse("Tapping $target, boss.", listOf(VeraCommand.TapText(target)), isAuthoritativeLocalReply = true)
                }
            }
        }

        // 4. Direct Phone Queries (Battery, Time, Date)
        if (lower.contains("battery") || lower.contains("பேட்டரி")) {
            return AiEngineResponse("Checking battery telemetry, boss.", listOf(VeraCommand.QueryBattery), isAuthoritativeLocalReply = true)
        }
        if (lower.contains("what time") || lower == "time" || lower.contains("டைம் என்ன") || lower.contains("நேரம் என்ன")) {
            return AiEngineResponse("Checking time, boss.", listOf(VeraCommand.QueryTime), isAuthoritativeLocalReply = true)
        }
        if (lower.contains("what date") || lower.contains("today's date") || lower.contains("what day") || lower.contains("தேதி என்ன")) {
            return AiEngineResponse("Checking date, boss.", listOf(VeraCommand.QueryDate), isAuthoritativeLocalReply = true)
        }

        // 5. Voice-Approved Calls & WhatsApp Messaging
        if (lower.startsWith("call ") || lower.contains("dial ")) {
            val digits = phoneNumberRegex.find(text)?.value?.replace(Regex("[^+\\d]"), "")
            if (!digits.isNullOrBlank()) {
                return AiEngineResponse(
                    replyText = "Opening dialer for $digits, boss.",
                    commands = listOf(VeraCommand.DialNumber(digits)),
                    isAuthoritativeLocalReply = true,
                    requiresVoiceApproval = true,
                    approvalQuestion = "Boss, should I open the dialer for $digits?"
                )
            }
        }
        if (lower.contains("whatsapp") && (lower.contains("send") || lower.contains("message") || lower.contains("text") || lower.contains("say"))) {
            val msg = text.replace(Regex("(?i).*?(?:saying|say|message|text|send)\\s+(?:on whatsapp\\s+)?"), "")
                .replace(Regex("(?i)\\bon whatsapp\\b"), "")
                .trim()
                .ifBlank { "Hello" }
            return AiEngineResponse(
                replyText = "Drafting your WhatsApp message, boss.",
                commands = listOf(VeraCommand.SendWhatsApp(msg)),
                isAuthoritativeLocalReply = true,
                requiresVoiceApproval = true,
                approvalQuestion = "Boss, should I open WhatsApp with the message: $msg?"
            )
        }

        // 6. Media, Flashlight, Volume, Timer, Alarm
        when {
            lower == "pause" || lower.contains("pause music") || lower.contains("stop music") ->
                return AiEngineResponse("Pausing playback, boss.", listOf(VeraCommand.MediaControl("pause")), isAuthoritativeLocalReply = true)
            lower.contains("resume music") || lower == "play music" ->
                return AiEngineResponse("Resuming playback, boss.", listOf(VeraCommand.MediaControl("play")), isAuthoritativeLocalReply = true)
            lower.contains("next song") || lower.contains("next track") || lower == "skip" ->
                return AiEngineResponse("Next track, boss.", listOf(VeraCommand.MediaControl("next")), isAuthoritativeLocalReply = true)
            lower.contains("previous song") || lower.contains("previous track") ->
                return AiEngineResponse("Previous track, boss.", listOf(VeraCommand.MediaControl("previous")), isAuthoritativeLocalReply = true)
        }
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("டார்ச்")) {
            val turnOff = hasOffKeyword(lower)
            return AiEngineResponse(
                replyText = if (tamil) (if (turnOff) "டார்ச் ஆஃப் பண்றேன் பாஸ்." else "டார்ச் ஆன் பண்றேன் பாஸ்.") else (if (turnOff) "Torch off, boss." else "Torch on, boss."),
                commands = listOf(VeraCommand.SetFlashlight(!turnOff)),
                isAuthoritativeLocalReply = true
            )
        }
        if (lower.contains("unmute")) {
            return AiEngineResponse("Audio unmuted, boss.", listOf(VeraCommand.SetMute(false)), isAuthoritativeLocalReply = true)
        }
        if (lower.contains("mute") || lower.contains("silent")) {
            return AiEngineResponse("Audio muted, boss.", listOf(VeraCommand.SetMute(true)), isAuthoritativeLocalReply = true)
        }
        if (lower.contains("volume") || lower.contains("சத்தம்")) {
            val down = lower.contains("down") || lower.contains("low") || lower.contains("reduce") || lower.contains("quiet") || lower.contains("குறை")
            return AiEngineResponse(
                replyText = if (down) "Lowering volume, boss." else "Raising volume, boss.",
                commands = listOf(VeraCommand.AdjustVolume(increase = !down)),
                isAuthoritativeLocalReply = true
            )
        }
        if (lower.contains("timer")) {
            val amt = numberRegex.find(lower)?.value?.toIntOrNull() ?: 5
            val seconds = if (lower.contains("sec")) amt else amt * 60
            return AiEngineResponse("Timer set, boss.", listOf(VeraCommand.SetTimer(seconds)), isAuthoritativeLocalReply = true)
        }
        if (lower.contains("alarm") || lower.contains("அலாரம்")) {
            val match = timeRegex.find(lower)
            var hour = match?.groupValues?.get(1)?.toIntOrNull() ?: 7
            val minute = match?.groupValues?.get(2)?.toIntOrNull() ?: 0
            val ampm = match?.groupValues?.get(3)?.lowercase().orEmpty()
            if (ampm == "pm" && hour < 12) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            return AiEngineResponse(
                replyText = "Alarm armed for $hour:${minute.toString().padStart(2, '0')}, boss.",
                commands = listOf(VeraCommand.SetAlarm(hour, minute)),
                isAuthoritativeLocalReply = true
            )
        }

        // 7. YouTube play / Open App
        if (lower.contains("youtube") && (lower.contains("play") || lower.contains("search") || lower.contains("find"))) {
            val query = text.replace(Regex("(?i)\\b(open|youtube|play|search|find|on|for|in|boss|vera)\\b"), " ").trim().ifBlank { "music" }
            return AiEngineResponse(
                replyText = "Playing $query on YouTube, boss.",
                commands = listOf(VeraCommand.SearchYouTube(query)),
                isAuthoritativeLocalReply = true
            )
        }
        val appKeywords = mapOf(
            "youtube" to "youtube", "whatsapp" to "whatsapp", "maps" to "maps",
            "instagram" to "instagram", "spotify" to "spotify", "chrome" to "chrome",
            "camera" to "camera", "கேமரா" to "camera", "accessibility" to "accessibility",
            "settings" to "settings", "dialer" to "dialer"
        )
        if (lower.contains("open") || lower.contains("launch") || lower.contains("திற")) {
            val matched = appKeywords.entries.firstOrNull { (k, _) -> lower.contains(k) }
            if (matched != null) {
                return AiEngineResponse(
                    replyText = if (tamil) "சரி பாஸ், ${matched.value} திறக்கிறேன்." else "Opening ${matched.value}, boss.",
                    commands = listOf(VeraCommand.OpenApp(matched.value)),
                    isAuthoritativeLocalReply = true
                )
            }
        }

        // 8. Smart Home Scenes
        if (lower.contains("closing") || lower.contains("lockdown") || lower.contains("மூடு") || lower.contains("shop close")) {
            val scene = scenes.firstOrNull { it.name.contains("closing", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = if (tamil) "சரி பாஸ், க்ளோசிங் லாக்டவுன் ஆக்டிவேட் பண்ணியாச்சு." else "Closing lockdown engaged, boss. All lights down, doors sealed, security armed.",
                    commands = listOf(VeraCommand.RunScene(scene.id), VeraCommand.ArmSecurity),
                    isAuthoritativeLocalReply = true
                )
            }
        }
        if (lower.contains("morning") || lower.contains("open shop") || lower.contains("open store") || lower.contains("காலை")) {
            val scene = scenes.firstOrNull { it.name.contains("morning", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse(
                    replyText = if (tamil) "குட் மார்னிங் பாஸ். எல்லா சிஸ்டமும் ரெடி!" else "Good morning, boss. Showroom lighting and climate are online.",
                    commands = listOf(VeraCommand.RunScene(scene.id)),
                    isAuthoritativeLocalReply = true
                )
            }
        }
        if (lower.contains("energy") || lower.contains("save power") || lower.contains("மின்சாரம்")) {
            val scene = scenes.firstOrNull { it.name.contains("energy", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse("Energy saver engaged, boss.", listOf(VeraCommand.RunScene(scene.id)), isAuthoritativeLocalReply = true)
            }
        }
        if (lower.contains("evening") || lower.contains("welcome home") || lower.contains("மாலை")) {
            val scene = scenes.firstOrNull { it.name.contains("evening", ignoreCase = true) }
            if (scene != null) {
                return AiEngineResponse("Welcome home, boss. Setting evening ambience.", listOf(VeraCommand.RunScene(scene.id)), isAuthoritativeLocalReply = true)
            }
        }

        // 9. Smart Locks (Voice Approval required to UNLOCK!)
        if (lower.contains("unlock") || (lower.contains("திற") && (lower.contains("door") || lower.contains("கதவு") || lower.contains("lock")))) {
            val lock = findMatchingDevice(lower, devices, DeviceType.LOCK)
            if (lock != null) {
                return AiEngineResponse(
                    replyText = "Unlocking ${lock.name}, boss.",
                    commands = listOf(VeraCommand.SetLock(lock.id, locked = false)),
                    isAuthoritativeLocalReply = true,
                    requiresVoiceApproval = true,
                    approvalQuestion = if (tamil) "பாஸ், ${lock.name} அன்லாக் பண்ணட்டுமா?" else "Boss, confirm I should unlock ${lock.name}?"
                )
            }
        }
        if (lower.contains("lock") || lower.contains("பூட்டு") || lower.contains("arm")) {
            val locks = devices.filter { it.type == DeviceType.LOCK }
            val targetLock = findMatchingDevice(lower, devices, DeviceType.LOCK)
            val toLock = if (lower.contains("all") || targetLock == null) locks else listOf(targetLock)
            if (toLock.isNotEmpty()) {
                return AiEngineResponse(
                    replyText = if (tamil) "எல்லா கதவுகளும் லாக் பண்ணிட்டேன் பாஸ்." else "All doors locked and perimeter armed, boss.",
                    commands = toLock.map { VeraCommand.SetLock(it.id, locked = true) } + VeraCommand.ArmSecurity,
                    isAuthoritativeLocalReply = true
                )
            }
        }

        // 10. Climate / Thermostat
        if (lower.contains("ac") || lower.contains("thermostat") || lower.contains("temp") || lower.contains("cool") || lower.contains("ஏசி")) {
            val ac = findMatchingDevice(lower, devices, DeviceType.THERMOSTAT)
            if (ac != null) {
                if (hasOffKeyword(lower)) {
                    return AiEngineResponse("Air conditioning shut down, boss.", listOf(VeraCommand.ToggleDevice(ac.id, false)), isAuthoritativeLocalReply = true)
                }
                val parsedTemp = numberRegex.find(lower)?.value?.toFloatOrNull()?.coerceIn(16f, 30f)
                return if (parsedTemp != null) {
                    AiEngineResponse(
                        replyText = if (tamil) "சரி பாஸ், ஏசி ${"%.0f".format(parsedTemp)} டிகிரிக்கு செட் பண்ணியாச்சு." else "Okay boss, setting climate to ${"%.0f".format(parsedTemp)} degrees.",
                        commands = listOf(VeraCommand.ToggleDevice(ac.id, true), VeraCommand.SetThermostat(ac.id, parsedTemp)),
                        isAuthoritativeLocalReply = true
                    )
                } else {
                    AiEngineResponse("Currently ${"%.0f".format(ac.currentTemp)} degrees, target set to ${"%.0f".format(ac.targetTemp)}, boss.", isAuthoritativeLocalReply = true)
                }
            }
        }

        // 11. Lights & Dimming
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
                    return AiEngineResponse("Dimming to $pct percent, boss.", matchedLights.map { VeraCommand.DimDevice(it.id, pct) }, isAuthoritativeLocalReply = true)
                }
                val turnOff = hasOffKeyword(lower)
                val turnOn = hasOnKeyword(lower)
                val targetState = when {
                    turnOff -> false
                    turnOn -> true
                    else -> !matchedLights.first().isOn
                }
                return AiEngineResponse(
                    replyText = if (tamil) (if (targetState) "சரி பாஸ், லைட் ஆன் பண்ணிட்டேன்." else "சரி பாஸ், லைட் ஆஃப் பண்ணிட்டேன்.") else (if (targetState) "Lights online, boss." else "Lights off, boss."),
                    commands = matchedLights.map { VeraCommand.ToggleDevice(it.id, targetState) },
                    isAuthoritativeLocalReply = true
                )
            }
        }

        // 12. Business Posters, Reviews & Offers
        if (lower.contains("poster") || lower.contains("banner") || lower.contains("flyer") || lower.contains("போஸ்டர்") || lower.contains("பேனர்")) {
            val discount = numberRegex.find(lower)?.value?.let { "$it% OFF" } ?: "SPECIAL OFFER"
            val title = text
                .replace(Regex("(?i)\\b(create|make|generate|ready|design|a|an|for|business|offer|poster|banner|flyer|please)\\b"), " ")
                .replace(Regex("(போஸ்டர்|பேனர்|ரெடி|பண்ணு|உருவாக்கு|கிரியேட்)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Grand Weekend Sale" }
            return AiEngineResponse(
                replyText = if (tamil) "சரி பாஸ், $discount போஸ்டர் இப்பவே ரெடி பண்ணி கேலரில சேவ் பண்றேன்." else "Right away, boss. Creating your $discount poster now.",
                commands = listOf(VeraCommand.GeneratePoster(title, discount)),
                isAuthoritativeLocalReply = true
            )
        }
        if (lower.contains("review") || lower.contains("reply") || lower.contains("ரிவ்யூ")) {
            val pending = reviews.filter { it.status == ReviewStatus.PENDING }
            return if (pending.isEmpty()) {
                AiEngineResponse("All customer reviews are answered, boss.", isAuthoritativeLocalReply = true)
            } else {
                val top = pending.first()
                AiEngineResponse("You have ${pending.size} pending reviews, boss. Top draft for ${top.author}: ${top.aiDraftReply}", isAuthoritativeLocalReply = true)
            }
        }
        if (lower.contains("offer") || lower.contains("post") || lower.contains("promo") || lower.contains("ஆஃபர்")) {
            val discount = numberRegex.find(lower)?.value?.let { "$it% OFF" } ?: "WEEKEND DEAL"
            return AiEngineResponse(
                replyText = "Okay boss, drafted a $discount campaign for $businessName.",
                commands = listOf(VeraCommand.CreateOfferPost("Fresh $discount", "Limited-time $discount at $businessName!", discount)),
                isAuthoritativeLocalReply = true
            )
        }

        // 13. Non-authoritative fallback -> allows RemoteLlmEngine (free zero-key AI or BYO LLM) to reply intelligently!
        val offlineFallback = when {
            lower.contains("thank") || lower.contains("நன்றி") -> if (tamil) "எப்போதும் உங்க சேவைக்கு ரெடி பாஸ்." else "Anytime, boss."
            lower.contains("status") || lower.contains("energy") || lower.contains("power") ->
                "${devices.count { it.isOn }} systems online drawing ${devices.sumOf { it.powerWatts }} watts, boss. Everything looks nominal."
            else -> if (tamil) "சரி பாஸ், கேட்குறேன். நான் எப்படி உதவட்டும்?" else "Right here, boss. Tell me what you need and I'll handle it."
        }
        return AiEngineResponse(
            replyText = offlineFallback,
            isAuthoritativeLocalReply = false
        )
    }

    private fun navReply(key: String, reply: String) = AiEngineResponse(
        replyText = reply,
        commands = listOf(VeraCommand.NavAction(key)),
        isAuthoritativeLocalReply = true
    )

    fun generateReviewReply(review: CustomerReview, businessName: String): String = when {
        review.rating >= 5 -> "Thank you so much, ${review.author}! We look forward to welcoming you again at $businessName."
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
