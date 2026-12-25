package com.vera.open.data.creator

import com.vera.open.data.links.InspectedLink
import com.vera.open.data.links.LinkKind

data class GrowthAudit(
    val score: Int,
    val issues: List<String>,
    val fixesTamil: List<String>,
    val suggestedVideoPrompt: String
) {
    fun toTamilSpokenReport(): String {
        val issueText = if (issues.isEmpty()) "டைட்டில் நல்லா இருக்கு, ஆனா முதல் 3 வினாடி ஹூக்கை இன்னும் ஷார்ப் ஆக்கலாம்."
        else issues.take(2).joinToString(". ")
        val fixText = fixesTamil.take(2).joinToString(". ")
        return "பாஸ், ஸ்கோர் நூத்துக்கு $score. $issueText $fixText இதுக்கு புது ரியலிஸ்டிக் வீடியோ இப்பவே ஜெனரேட் பண்ணட்டுமா?"
    }
}

/**
 * Diagnoses why YouTube or Instagram videos/reels aren't getting views using
 * title CTR heuristics, hook power, keyword density, and retention best practices.
 */
object CreatorGrowthEngine {

    private val hookWords = listOf(
        "how", "why", "secret", "mistake", "stop", "best", "top", "hack", "shocking",
        "free", "viral", "tips", "truth", "never", "vs", "2026", "tamil",
        "எப்படி", "ஏன்", "ரகசியம்", "தப்பு", "சிறந்த", "இலவசம்"
    )

    fun auditLink(link: InspectedLink): GrowthAudit {
        val title = link.title.trim()
        val lower = title.lowercase()
        val issues = mutableListOf<String>()
        val fixes = mutableListOf<String>()
        var score = 78

        if (title.isBlank()) {
            score -= 22
            issues.add("டைட்டில் மற்றும் டிஸ்கிரிப்ஷன் தெளிவா படிக்க முடியல")
            fixes.add("முதல் 3 வினாடியில் ஆச்சரியம் தர மாதிரி ஸ்ட்ராங் ஹூக் போடுங்க")
        } else {
            if (title.length < 28) {
                score -= 14
                issues.add("டைட்டில் ரொம்ப சின்னதா இருக்கு, சர்ச் கீவேர்ட்ஸ் போதாது")
                fixes.add("டைட்டிலை 45 முதல் 60 எழுத்துக்களுக்குள்ள கீவேர்டோட எழுதுங்க")
            } else if (title.length > 75) {
                score -= 10
                issues.add("டைட்டில் ரொம்ப நீளமா இருக்கறதால மொபைல்ல கட் ஆகும்")
                fixes.add("முக்கியமான வார்த்தையை முதல் 40 எழுத்துக்குள்ள வைங்க")
            }
            val hasHook = hookWords.any { lower.contains(it) } || title.contains("?") || title.any { it.isDigit() }
            if (!hasHook) {
                score -= 16
                issues.add("டைட்டில்ல curiosity ஹூக் அல்லது நம்பர் இல்ல")
                fixes.add("எப்படி, ஏன், அல்லது 3 சீக்ரெட் மாதிரி ஹூக் சேர்த்தா CTR உடனே ஏறும்")
            }
        }

        if (link.kind == LinkKind.INSTAGRAM) {
            fixes.add("ரூல்: 1.5 செகண்ட்ல கேமரா மோஷன் மற்றும் 5 நிச் ஹேஷ்டேக்ஸ் மட்டும் யூஸ் பண்ணுங்க")
        } else {
            fixes.add("முதல் 5 வினாடி இன்ட்ரோ கட் பண்ணி நேரடியா வேல்யூ கொடுங்க, தினமும் ஒரே டைம்ல போடுங்க")
        }

        val topic = title.ifBlank { "trending viral creator studio neon cinematic setup" }
        val videoPrompt = "ultra realistic viral vertical short film about $topic, high contrast dynamic lighting, dramatic motion"

        return GrowthAudit(
            score = score.coerceIn(25, 96),
            issues = issues,
            fixesTamil = fixes,
            suggestedVideoPrompt = videoPrompt
        )
    }

    fun generalTamilAdvice(platform: String): String {
        val isInsta = platform.lowercase().contains("insta")
        return if (isInsta) {
            "பாஸ், Instagram ரீல்ஸ்ல வியூஸ் ஏன் போலன்னா, முதல் 2 வினாடி ஹூக் வீக்கா இருந்தா மக்கள் ஸ்க்ரோல் பண்ணிருவாங்க. தெளிவான கவர், 5 டார்கெட்டட் ஹேஷ்டேக், மற்றும் டெக்ஸ்ட் கேப்ஷனோட ஃபாஸ்ட் கட்ஸ் யூஸ் பண்ணுங்க. புது ரீல் வீடியோ ஜெனரேட் பண்ணட்டுமா?"
        } else {
            "பாஸ், YouTube-ல வியூஸ் வராததுக்கு முக்கிய காரணம் லோ CTR தம்ப்நெய்ல் மற்றும் முதல் 10 வினாடி ஸ்லோ இன்ட்ரோ. க்யூரியாசிட்டி டைட்டில், பிரைட் தம்ப்நெய்ல், மற்றும் ஷார்ப் ஹூக் வச்சா வியூஸ் கண்டிப்பா ஏறும். ஒரு வீடியோ ஐடியா ஜெனரேட் பண்ணட்டுமா?"
        }
    }
}
