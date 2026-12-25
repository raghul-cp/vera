package com.vera.open.data.links

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class LinkKind {
    YOUTUBE,
    INSTAGRAM,
    GITHUB,
    WEB
}

data class InspectedLink(
    val url: String,
    val kind: LinkKind,
    val title: String = "",
    val description: String = "",
    val author: String = "",
    val extraInfo: String = ""
) {
    fun buildTamilQuestion(): String = when (kind) {
        LinkKind.YOUTUBE -> {
            val name = title.ifBlank { "இந்த YouTube லிங்க்" }
            "பாஸ், $name பார்த்தேன். இதுல வியூஸ் ஏன் போலன்னு அனலைஸ் பண்ணட்டுமா, இல்ல புது டைட்டில் ஹேஷ்டேக் கொடுத்து இதுக்கு வீடியோ ஜெனரேட் பண்ணட்டுமா?"
        }
        LinkKind.INSTAGRAM ->
            "பாஸ், இந்த Instagram லிங்கைப் பார்த்தேன். இதுல ரீச் ஏன் கம்மியா இருக்குன்னு செக் பண்ணி ஹூக் ஹேஷ்டேக் கொடுக்கட்டுமா, இல்ல புது ரீல் வீடியோ ஜெனரேட் பண்ணட்டுமா?"
        LinkKind.GITHUB -> {
            val repo = title.ifBlank { "இந்த GitHub ரிப்போ" }
            "பாஸ், $repo ரிப்போவைப் பார்த்தேன். இதோட முழு சம்மரி சொல்லட்டுமா, இல்ல இதுல என்ன பீச்சர்ஸ் அப்டேட் பண்ணலாம்னு ஐடியா கொடுக்கட்டுமா?"
        }
        LinkKind.WEB -> {
            val page = title.ifBlank { "இந்த லிங்க்" }
            "பாஸ், $page பார்த்தேன். இதோட சுருக்கம் சொல்லட்டுமா, இல்ல இதை வச்சு YouTube அல்லது Instagram வீடியோ ஐடியா உருவாக்கட்டுமா?"
        }
    }

    fun buildEnglishQuestion(): String = when (kind) {
        LinkKind.YOUTUBE -> "Boss, I got this YouTube link${if (title.isNotBlank()) " for $title" else ""}. Should I diagnose why views are low, rewrite the title and tags, or generate a new video?"
        LinkKind.INSTAGRAM -> "Boss, I got this Instagram link. Should I diagnose reach and give viral hooks and hashtags, or generate a new reel?"
        LinkKind.GITHUB -> "Boss, I got this GitHub repo${if (title.isNotBlank()) " $title" else ""}. Should I summarize it or suggest upgrades?"
        LinkKind.WEB -> "Boss, I got this link. Should I summarize it or turn it into a video script?"
    }
}

/**
 * Extracts URLs from pasted/shared text and fetches public metadata
 * (YouTube oEmbed, GitHub REST API, or HTML OpenGraph meta tags).
 */
object LinkWorkflowEngine {

    private val urlRegex = Regex("https?://[^\\s<>\"']+")

    fun extractFirstUrl(text: String): String? =
        urlRegex.find(text)?.value?.trimEnd('.', ',', ')', ']')

    fun classify(url: String): LinkKind {
        val l = url.lowercase()
        return when {
            l.contains("youtube.com") || l.contains("youtu.be") -> LinkKind.YOUTUBE
            l.contains("instagram.com") -> LinkKind.INSTAGRAM
            l.contains("github.com") -> LinkKind.GITHUB
            else -> LinkKind.WEB
        }
    }

    suspend fun inspect(url: String): InspectedLink = withContext(Dispatchers.IO) {
        val kind = classify(url)
        runCatching {
            when (kind) {
                LinkKind.YOUTUBE -> inspectYouTube(url)
                LinkKind.GITHUB -> inspectGitHub(url)
                LinkKind.INSTAGRAM, LinkKind.WEB -> inspectOpenGraph(url, kind)
            }
        }.getOrElse {
            InspectedLink(url = url, kind = kind)
        }
    }

    private fun inspectYouTube(url: String): InspectedLink {
        val encoded = URLEncoder.encode(url, "UTF-8")
        val raw = httpGet("https://www.youtube.com/oembed?url=$encoded&format=json")
        val json = JSONObject(raw)
        return InspectedLink(
            url = url,
            kind = LinkKind.YOUTUBE,
            title = json.optString("title"),
            author = json.optString("author_name"),
            description = "YouTube video by ${json.optString("author_name")}"
        )
    }

    private fun inspectGitHub(url: String): InspectedLink {
        val match = Regex("github\\.com/([^/]+)/([^/#?]+)").find(url)
            ?: return InspectedLink(url = url, kind = LinkKind.GITHUB)
        val owner = match.groupValues[1]
        val repo = match.groupValues[2].removeSuffix(".git")
        val raw = httpGet("https://api.github.com/repos/$owner/$repo")
        val json = JSONObject(raw)
        return InspectedLink(
            url = url,
            kind = LinkKind.GITHUB,
            title = json.optString("full_name", "$owner/$repo"),
            description = json.optString("description"),
            author = owner,
            extraInfo = "Stars: ${json.optInt("stargazers_count")}, Language: ${json.optString("language")}, Open issues: ${json.optInt("open_issues_count")}"
        )
    }

    private fun inspectOpenGraph(url: String, kind: LinkKind): InspectedLink {
        val html = httpGet(url).take(24000)
        val ogTitle = extractMeta(html, "og:title")
            ?: Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1)?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val ogDesc = extractMeta(html, "og:description")
            ?: extractMeta(html, "description").orEmpty()
        return InspectedLink(
            url = url,
            kind = kind,
            title = ogTitle.take(120),
            description = ogDesc.take(300)
        )
    }

    fun extractMeta(html: String, propertyName: String): String? {
        val p1 = Regex(
            "<meta[^>]+(?:property|name)=[\"']${Regex.escape(propertyName)}[\"'][^>]+content=[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        val p2 = Regex(
            "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"']${Regex.escape(propertyName)}[\"']",
            RegexOption.IGNORE_CASE
        )
        return p1.find(html)?.groupValues?.get(1)?.trim()
            ?: p2.find(html)?.groupValues?.get(1)?.trim()
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 8000
            setRequestProperty("User-Agent", "Mozilla/5.0 VeraOpen/3.0")
            instanceFollowRedirects = true
        }
        return try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
