package com.linksync.app.util

import java.net.URI

/**
 * Result of parsing a raw clipboard or shared text string.
 */
data class ParsedLink(
    val url: String,
    val platform: String,
    val title: String = "",
    val author: String = "",
    val contentType: String = "VIDEO"
)

/**
 * Extracts clean HTTP/HTTPS URLs from mixed share-copy text and identifies the platform,
 * author, and title.
 */
object LinkParser {

    private val URL_REGEX = Regex(
        pattern = """https?://[^\s\u4e00-\u9fa5\u3000-\u303f\uff00-\uffef<>"{}|\\^`\[\]]+""",
        option = RegexOption.IGNORE_CASE
    )

    private val DOUYIN_AUTHOR_REGEX = Regex("""【(.*?)的(?:图文)?作品】""")
    private val DOUYIN_IMAGE_TEXT_REGEX = Regex("""【.*?的图文作品】""")
    private val TRAILING_PUNCTUATION = charArrayOf('.', ',', '!', '?', ';', ':', ')', ']', '}', '\'', '"')

    const val PLATFORM_XHS = "小红书"
    const val PLATFORM_DOUYIN = "抖音"
    const val PLATFORM_BILIBILI = "哔哩哔哩"
    const val PLATFORM_OTHER = "其他"

    /**
     * Extracts the first valid URL from [rawText] and classifies its platform, author, and title.
     * Returns null if no valid HTTP/HTTPS URL is found.
     */
    fun parse(rawText: String?): ParsedLink? {
        if (rawText.isNullOrBlank()) return null

        val match = URL_REGEX.find(rawText) ?: return null
        val cleanedUrl = match.value.trimEnd { it in TRAILING_PUNCTUATION }
        if (!isValidHttpUrl(cleanedUrl)) return null

        val platform = detectPlatform(cleanedUrl)
        val prefix = rawText.substring(0, match.range.first)
        val (author, title) = extractAuthorAndTitle(prefix, platform)
        val contentType = if (DOUYIN_IMAGE_TEXT_REGEX.containsMatchIn(rawText) || rawText.contains("的图文作品")) {
            "IMAGE_TEXT"
        } else {
            "VIDEO"
        }
        return ParsedLink(
            url = cleanedUrl,
            platform = platform,
            title = title,
            author = author,
            contentType = contentType
        )
    }

    /**
     * Classifies the platform based on the URL host/content.
     */
    fun detectPlatform(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains("xhslink.com") || lower.contains("xiaohongshu.com") -> PLATFORM_XHS
            lower.contains("v.douyin.com") ||
                lower.contains("douyin.com") ||
                lower.contains("iesdouyin.com") -> PLATFORM_DOUYIN
            lower.contains("b23.tv") ||
                lower.contains("bilibili.com") ||
                lower.contains("bili2233.cn") -> PLATFORM_BILIBILI
            else -> PLATFORM_OTHER
        }
    }

    private fun extractAuthorAndTitle(prefix: String, platform: String): Pair<String, String> {
        if (platform == PLATFORM_DOUYIN) {
            val authorMatch = DOUYIN_AUTHOR_REGEX.find(prefix)
            if (authorMatch != null) {
                val author = authorMatch.groupValues[1].trim()
                val rawTitle = prefix.substring(authorMatch.range.last + 1)
                return author to rawTitle.replace(Regex("""\s+"""), "")
            }
        }

        if (platform == PLATFORM_BILIBILI) {
            val cleaned = prefix
                .replace(Regex("""[【】]"""), "")
                .replace(Regex("""\s*[-_]\s*哔哩哔哩.*$"""), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val upMatch = Regex("""(?:UP主|作者)[:：]\s*([^\s,，/]+)""").find(cleaned)
            val author = upMatch?.groupValues?.get(1)?.trim().orEmpty()
            val title = if (upMatch != null) {
                cleaned.replace(upMatch.value, "").trim()
            } else {
                cleaned
            }
            return author to title
        }

        val cleanedTitle = prefix
            .replace(Regex("""^\s*\d+(\.\d+)?\s*复制打开抖音，看看\s*"""), "")
            .replace(Regex("""\s+"""), "")
        return "" to cleanedTitle
    }

    private fun isValidHttpUrl(url: String): Boolean {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }
}
