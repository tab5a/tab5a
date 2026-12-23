package com.tab5a.mobile.feature.community

import com.tab5a.mobile.core.network.PostMentionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MentionSupportTest {

    @Test
    fun `findActiveMentionToken detects at start, after whitespace, and multi-word kitchen names`() {
        val t1 = findActiveMentionToken("@sa", 3)
        assertNotNull(t1)
        assertEquals(0, t1!!.startIndex)
        assertEquals("sa", t1.query)

        val t2 = findActiveMentionToken("Hello @Mama Nadia", 17)
        assertNotNull(t2)
        assertEquals(6, t2!!.startIndex)
        assertEquals("Mama Nadia", t2.query)

        // Bare '@' opens suggestions
        assertEquals("", findActiveMentionToken("Hey @", 5)?.query)

        // Email address & space right after '@' & newline must NOT trigger
        assertNull(findActiveMentionToken("user@example.com", 10))
        assertNull(findActiveMentionToken("Hey @ ", 6))
        assertNull(findActiveMentionToken("@sara\nnext", 10))
    }

    @Test
    fun `insertMentionToken replaces active span and places cursor after trailing space`() {
        val text = "Love @ma today"
        val token = findActiveMentionToken(text, 8)!!
        val (updated, cursor) = insertMentionToken(text, token, "Mama Nadia")
        assertEquals("Love @Mama Nadia today", updated)
        assertEquals(16, cursor)

        val endText = "Love @ma"
        val endToken = findActiveMentionToken(endText, 8)!!
        val (updatedEnd, cursorEnd) = insertMentionToken(endText, endToken, "@sara_ali")
        assertEquals("Love @sara_ali ", updatedEnd)
        assertEquals(updatedEnd.length, cursorEnd)
    }

    @Test
    fun `pruneMentionsForText drops removed mentions and deduplicates`() {
        val drafts = listOf(
            MentionDraft("USER", 1L, "sara_ali"),
            MentionDraft("USER", 1L, "sara_ali"),
            MentionDraft("KITCHEN", 2L, "Mama Nadia"),
            MentionDraft("USER", 3L, "deleted_from_text")
        )
        val kept = pruneMentionsForText("Thanks @sara_ali and @Mama Nadia!", drafts)
        assertEquals(listOf(1L, 2L), kept.map { it.targetId })
    }

    @Test
    fun `findMentionSpans matches longest label first, respects boundaries, and preserves inactive flag`() {
        val mentions = listOf(
            PostMentionDto("KITCHEN", 1L, "Mama", isActive = true),
            PostMentionDto("KITCHEN", 2L, "Mama Nadia", isActive = true),
            PostMentionDto("USER", 3L, "gone", isActive = false)
        )
        val text = "Try @Mama Nadia, not test@Mama or <script>@gone</script> and @gone."
        val spans = findMentionSpans(text, mentions)
        assertEquals(2, spans.size)
        assertEquals(2L, spans[0].mention.targetId)
        assertEquals("@Mama Nadia", text.substring(spans[0].start, spans[0].end))
        assertTrue(spans[0].mention.isActive)

        assertEquals(3L, spans[1].mention.targetId)
        assertEquals("@gone", text.substring(spans[1].start, spans[1].end))
        assertFalse(spans[1].mention.isActive)
    }
}
