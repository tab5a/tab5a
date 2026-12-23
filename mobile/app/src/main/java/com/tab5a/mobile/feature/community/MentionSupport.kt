package com.tab5a.mobile.feature.community

import com.tab5a.mobile.core.network.PostMentionDto
import com.tab5a.mobile.core.network.PostMentionRequestDto

data class MentionDraft(
    val targetType: String, // "USER" or "KITCHEN"
    val targetId: Long,
    val label: String
) {
    fun toRequest(): PostMentionRequestDto = PostMentionRequestDto(
        targetType = targetType,
        targetId = targetId,
        label = label
    )
}

data class ActiveMentionToken(
    val startIndex: Int,
    val endIndex: Int,
    val query: String
)

data class MentionSpanMatch(
    val start: Int,
    val end: Int,
    val mention: PostMentionDto
)

private const val MAX_MENTION_QUERY_LENGTH = 40
private const val MAX_MENTION_SPACES = 2
private const val LEADING_BOUNDARY_CHARS = "([{\"'“‘"
private const val TRAILING_BOUNDARY_CHARS = ".,!?;:)]}'\"”’-/"

/**
 * Detects an active `@query` mention token directly before [cursor] in [text].
 * Requires `@` to be at index 0 or preceded by whitespace / opening punctuation,
 * and allows up to 2 spaces for multi-word kitchen or display names while stopping
 * on newlines, leading whitespace after `@`, or overly long tokens.
 */
fun findActiveMentionToken(text: String, cursor: Int): ActiveMentionToken? {
    val safeCursor = cursor.coerceIn(0, text.length)
    var spaces = 0
    var atIndex = -1
    var i = safeCursor - 1
    while (i >= 0 && safeCursor - i <= MAX_MENTION_QUERY_LENGTH + 1) {
        val ch = text[i]
        if (ch == '\n' || ch == '\r' || ch == '\t') return null
        if (ch == '@') {
            val validBefore = i == 0 || text[i - 1].isWhitespace() || text[i - 1] in LEADING_BOUNDARY_CHARS
            if (!validBefore) return null
            atIndex = i
            break
        }
        if (ch == ' ') {
            spaces++
            if (spaces > MAX_MENTION_SPACES) return null
        }
        i--
    }
    if (atIndex < 0) return null
    val query = text.substring(atIndex + 1, safeCursor)
    if (query.startsWith(' ')) return null
    return ActiveMentionToken(startIndex = atIndex, endIndex = safeCursor, query = query)
}

/**
 * Replaces [token] in [text] with `@<insertLabel>` (plus a single trailing space when
 * the following character is not already whitespace) and returns the new text and cursor index.
 */
fun insertMentionToken(text: String, token: ActiveMentionToken, insertLabel: String): Pair<String, Int> {
    val cleanLabel = insertLabel.trim().removePrefix("@").trim()
    val start = token.startIndex.coerceIn(0, text.length)
    val end = token.endIndex.coerceIn(start, text.length)
    val before = text.substring(0, start)
    val after = text.substring(end)
    val spacer = if (after.isNotEmpty() && after[0].isWhitespace()) "" else " "
    val inserted = "@$cleanLabel$spacer"
    return (before + inserted + after) to (before.length + inserted.length)
}

/**
 * Keeps only [drafts] whose `@<label>` token is still present in [text] with valid boundaries,
 * deduplicated by `(targetType, targetId)`.
 */
fun pruneMentionsForText(text: String, drafts: List<MentionDraft>): List<MentionDraft> {
    if (drafts.isEmpty() || text.isBlank()) return emptyList()
    val seen = HashSet<String>()
    return drafts.filter { draft ->
        val label = draft.label.trim().removePrefix("@")
        if (label.isEmpty()) return@filter false
        val key = "${draft.targetType.uppercase()}:${draft.targetId}"
        if (!seen.add(key)) return@filter false
        containsMentionToken(text, label)
    }
}

private fun containsMentionToken(text: String, label: String): Boolean {
    val needle = "@$label"
    var fromIndex = 0
    while (fromIndex <= text.length - needle.length) {
        val idx = text.indexOf(needle, startIndex = fromIndex, ignoreCase = true)
        if (idx < 0) return false
        val end = idx + needle.length
        val validStart = idx == 0 || text[idx - 1].isWhitespace() || text[idx - 1] in LEADING_BOUNDARY_CHARS
        val validEnd = end == text.length || text[end].isWhitespace() || text[end] in TRAILING_BOUNDARY_CHARS
        if (validStart && validEnd) return true
        fromIndex = idx + 1
    }
    return false
}

/**
 * Finds all non-overlapping `@mention` spans in [text] matching the server-resolved [mentions].
 * Longest labels are matched first so `@Mama's Kitchen` takes precedence over `@Mama`.
 * Plain text outside matched spans is never interpreted as HTML.
 */
fun findMentionSpans(text: String, mentions: List<PostMentionDto>): List<MentionSpanMatch> {
    if (text.isEmpty() || mentions.isEmpty()) return emptyList()
    val ordered = mentions
        .mapNotNull { m ->
            val label = m.label.trim().removePrefix("@")
            if (label.isEmpty()) null else label to m
        }
        .sortedByDescending { it.first.length }

    val occupied = BooleanArray(text.length)
    val matches = mutableListOf<MentionSpanMatch>()
    for ((label, mention) in ordered) {
        val needle = "@$label"
        var fromIndex = 0
        while (fromIndex <= text.length - needle.length) {
            val idx = text.indexOf(needle, startIndex = fromIndex, ignoreCase = true)
            if (idx < 0) break
            val end = idx + needle.length
            val validStart = idx == 0 || text[idx - 1].isWhitespace() || text[idx - 1] in LEADING_BOUNDARY_CHARS
            val validEnd = end == text.length || text[end].isWhitespace() || text[end] in TRAILING_BOUNDARY_CHARS
            if (validStart && validEnd) {
                var overlaps = false
                for (pos in idx until end) {
                    if (occupied[pos]) {
                        overlaps = true
                        break
                    }
                }
                if (!overlaps) {
                    for (pos in idx until end) occupied[pos] = true
                    matches.add(MentionSpanMatch(idx, end, mention))
                }
            }
            fromIndex = idx + 1
        }
    }
    return matches.sortedBy { it.start }
}
