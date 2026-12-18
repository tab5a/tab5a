package com.tab5a.backend.community.service

import java.util.Locale

internal object CommunityTextSanitizer {
    private val DISALLOWED_CONTROL_CHARS = Regex("[\\p{Cntrl}&&[^\\n\\t]]")
    private val HTML_TAG_REGEX = Regex("<[^>]*>")
    private val EXCESS_NEWLINES = Regex("\\n{4,}")

    /**
     * Strips disallowed control characters and raw HTML tags while preserving plain user text & line breaks.
     */
    fun sanitize(raw: String): String = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace(DISALLOWED_CONTROL_CHARS, "")
        .replace(HTML_TAG_REGEX, "")
        .replace(EXCESS_NEWLINES, "\n\n\n")
        .trim()

    fun toLikePattern(raw: String?, maxLength: Int = 100): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val bounded = trimmed.take(maxLength)
        val escaped = bounded
            .lowercase(Locale.ROOT)
            .replace("!", "!!")
            .replace("%", "!%")
            .replace("_", "!_")
        return "%$escaped%"
    }
}
