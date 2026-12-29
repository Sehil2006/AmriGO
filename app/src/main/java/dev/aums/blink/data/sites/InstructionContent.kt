package dev.aums.blink.data.sites

import dev.aums.blink.data.auth.PortalEndpoints
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** A run of assignment instruction text: plain text or a clickable web link. */
sealed interface InstructionSegment {
    data class PlainText(val text: String) : InstructionSegment
    data class WebLink(val text: String, val url: String) : InstructionSegment
}

/**
 * Builds the renderable pieces of assignment instructions.
 *
 * The portal stores instructions as rich text. [SitesParser] keeps the plain
 * text in `AssignmentDetail.instructions` and the real anchors (visible label
 * plus resolved href) in `AssignmentDetail.instructionLinks`. Anchored labels
 * are matched back to their positions in the text first, so a link such as
 * "Questions here" stays clickable even though the label is not a URL. Any
 * bare `http(s)://` or `www.` URLs left in the plain text are linkified too.
 *
 * Only http(s) URLs with a dotted host are exposed; other schemes such as
 * `javascript:`, `mailto:` or `ftp:` stay plain text.
 */
object InstructionContent {

    private val portalHost: String by lazy { PortalEndpoints.BASE_URL.toHttpUrl().host }

    private val bareUrl = Regex(
        """(?i)(?<![\p{L}\p{N}_@])(?:https?://|www\.)[^\s<>"'`]+""",
    )
    private val trailingPunctuation = setOf(
        '.', ',', ';', ':', '!', '?', '\'', '"', '*', '_',
    )

    /**
     * Splits [text] into plain-text and clickable-link segments, preferring the
     * real anchors in [links] over bare-URL detection.
     */
    fun segments(
        text: String,
        links: List<InstructionLink> = emptyList(),
    ): List<InstructionSegment> {
        if (text.isEmpty()) return emptyList()
        val segments = mutableListOf<InstructionSegment>()
        var cursor = 0
        for (anchor in anchoredRanges(text, links)) {
            if (anchor.start > cursor) {
                segments += splitBareUrls(text.substring(cursor, anchor.start))
            }
            segments += InstructionSegment.WebLink(
                text = text.substring(anchor.start, anchor.end),
                url = anchor.url,
            )
            cursor = anchor.end
        }
        if (cursor < text.length) {
            segments += splitBareUrls(text.substring(cursor))
        }
        return mergePlainText(segments)
    }

    /**
     * True for authenticated AUMS content files (for example a linked PDF in
     * `/access/content/...`). Those are fetched with the app's portal session
     * and opened in the document viewer instead of an unauthenticated browser.
     */
    fun isPortalContentUrl(url: String): Boolean {
        val parsed = url.toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps) return false
        return parsed.host.equals(portalHost, ignoreCase = true) &&
            parsed.encodedPath.startsWith("/access/content/")
    }

    private data class AnchorRange(val start: Int, val end: Int, val url: String)

    private fun anchoredRanges(text: String, links: List<InstructionLink>): List<AnchorRange> {
        if (links.isEmpty()) return emptyList()
        val ranges = mutableListOf<AnchorRange>()
        var cursor = 0
        for (link in links) {
            val label = link.text
            if (label.isBlank() || !isHttpLink(link.url)) continue
            val start = text.indexOf(label, cursor)
            if (start < 0) continue
            val end = start + label.length
            ranges += AnchorRange(start, end, link.url)
            cursor = end
        }
        return ranges
    }

    private fun splitBareUrls(text: String): List<InstructionSegment> {
        if (text.isEmpty()) return emptyList()
        val segments = mutableListOf<InstructionSegment>()
        var cursor = 0
        for (match in bareUrl.findAll(text)) {
            val start = match.range.first
            if (start < cursor) continue
            val trimmed = trimTrailingPunctuation(match.value)
            val url = linkUrlFor(trimmed) ?: continue
            if (start > cursor) {
                segments += InstructionSegment.PlainText(text.substring(cursor, start))
            }
            segments += InstructionSegment.WebLink(text = trimmed, url = url)
            cursor = start + trimmed.length
        }
        if (cursor < text.length) {
            segments += InstructionSegment.PlainText(text.substring(cursor))
        }
        return segments
    }

    private fun linkUrlFor(candidate: String): String? {
        if (candidate.isEmpty()) return null
        val withScheme = if (candidate.startsWith("www.", ignoreCase = true)) {
            "https://$candidate"
        } else {
            candidate
        }
        val parsed = withScheme.toHttpUrlOrNull() ?: return null
        if (parsed.host.isBlank() || !parsed.host.contains('.')) return null
        return withScheme
    }

    private fun isHttpLink(url: String): Boolean {
        val parsed = url.toHttpUrlOrNull() ?: return false
        return (parsed.scheme == "https" || parsed.scheme == "http") &&
            parsed.host.contains('.')
    }

    private fun mergePlainText(segments: List<InstructionSegment>): List<InstructionSegment> {
        val merged = mutableListOf<InstructionSegment>()
        for (segment in segments) {
            val last = merged.lastOrNull()
            if (segment is InstructionSegment.PlainText &&
                last is InstructionSegment.PlainText
            ) {
                merged[merged.lastIndex] = InstructionSegment.PlainText(last.text + segment.text)
            } else {
                merged += segment
            }
        }
        return merged
    }

    private fun trimTrailingPunctuation(candidate: String): String {
        var end = candidate.length
        while (end > 0) {
            val ch = candidate[end - 1]
            val drop = when {
                ch in trailingPunctuation -> true
                ch == ')' -> countBefore(candidate, end, ')') > countBefore(candidate, end, '(')
                ch == ']' -> countBefore(candidate, end, ']') > countBefore(candidate, end, '[')
                ch == '}' -> countBefore(candidate, end, '}') > countBefore(candidate, end, '{')
                else -> false
            }
            if (!drop) break
            end--
        }
        return candidate.substring(0, end)
    }

    private fun countBefore(text: String, end: Int, target: Char): Int {
        var count = 0
        for (index in 0 until end) {
            if (text[index] == target) count++
        }
        return count
    }
}
