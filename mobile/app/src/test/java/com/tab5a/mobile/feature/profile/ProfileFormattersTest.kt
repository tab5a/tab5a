package com.tab5a.mobile.feature.profile

import com.tab5a.mobile.core.network.OwnedKitchenSummaryDto
import com.tab5a.mobile.core.network.PublicProfileDto
import com.tab5a.mobile.core.network.UserProfileDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class ProfileFormattersTest {

    @Test
    fun `formatCompactCount handles boundaries cleanly`() {
        assertEquals("0", ProfileFormatters.formatCompactCount(-5))
        assertEquals("0", ProfileFormatters.formatCompactCount(0))
        assertEquals("14", ProfileFormatters.formatCompactCount(14))
        assertEquals("999", ProfileFormatters.formatCompactCount(999))
        assertEquals("1k", ProfileFormatters.formatCompactCount(1_000))
        assertEquals("1.2k", ProfileFormatters.formatCompactCount(1_250))
        assertEquals("125k", ProfileFormatters.formatCompactCount(125_400))
        assertEquals("1M", ProfileFormatters.formatCompactCount(1_000_000))
        assertEquals("2.4M", ProfileFormatters.formatCompactCount(2_450_000))
    }

    @Test
    fun `formatRelativeTime formats seconds minutes hours days and date fallback`() {
        val now = Instant.parse("2026-12-17T12:00:00Z")
        assertEquals("Just now", ProfileFormatters.formatRelativeTime("2026-12-17T11:59:20Z", now, ZoneOffset.UTC))
        assertEquals("1 min ago", ProfileFormatters.formatRelativeTime("2026-12-17T11:58:30Z", now, ZoneOffset.UTC))
        assertEquals("5 mins ago", ProfileFormatters.formatRelativeTime("2026-12-17T11:55:00Z", now, ZoneOffset.UTC))
        assertEquals("1 hr ago", ProfileFormatters.formatRelativeTime("2026-12-17T11:00:00Z", now, ZoneOffset.UTC))
        assertEquals("2 hrs ago", ProfileFormatters.formatRelativeTime("2026-12-17T10:00:00Z", now, ZoneOffset.UTC))
        assertEquals("Yesterday", ProfileFormatters.formatRelativeTime("2026-12-16T08:00:00Z", now, ZoneOffset.UTC))
        assertEquals("3 days ago", ProfileFormatters.formatRelativeTime("2026-12-14T12:00:00Z", now, ZoneOffset.UTC))
        assertEquals("Dec 1", ProfileFormatters.formatRelativeTime("2026-12-01T12:00:00Z", now, ZoneOffset.UTC))
        assertEquals("", ProfileFormatters.formatRelativeTime("not-a-date", now, ZoneOffset.UTC))
        assertEquals("", ProfileFormatters.formatRelativeTime("", now, ZoneOffset.UTC))
    }

    @Test
    fun `categoryLabel maps known enums and formats unknown values`() {
        assertEquals("Recipe", ProfileFormatters.categoryLabel("RECIPES"))
        assertEquals("Kitchen Hack", ProfileFormatters.categoryLabel("KITCHEN_HACKS"))
        assertEquals("Review", ProfileFormatters.categoryLabel("REVIEWS"))
        assertEquals("Q&A", ProfileFormatters.categoryLabel("QA"))
        assertEquals("Healthy", ProfileFormatters.categoryLabel("HEALTHY"))
        assertEquals("Street Food", ProfileFormatters.categoryLabel("street_food"))
        assertEquals("Story", ProfileFormatters.categoryLabel(" "))
    }

    @Test
    fun `displayTitleAndExcerpt handles explicit title multiline and single-line captions`() {
        assertEquals(
            "Hawawshi" to "Crispy baladi bread",
            ProfileFormatters.displayTitleAndExcerpt("  Hawawshi  ", "  Crispy baladi bread  ")
        )
        assertEquals(
            "First line" to "Second line body",
            ProfileFormatters.displayTitleAndExcerpt(null, "First line\nSecond line body")
        )
        val (singleTitle, singleExcerpt) = ProfileFormatters.displayTitleAndExcerpt(null, "Just a short caption")
        assertNull(singleTitle)
        assertEquals("Just a short caption", singleExcerpt)

        val (emptyTitle, emptyExcerpt) = ProfileFormatters.displayTitleAndExcerpt("  ", "  ")
        assertNull(emptyTitle)
        assertEquals("", emptyExcerpt)
    }

    @Test
    fun `buildShareProfileText includes handle kitchen bio location and tagline`() {
        val vendorProfile = UserProfileDto(
            id = 7L,
            name = "Salma",
            handle = "salma_eats",
            bio = "Home baker\nSecond line ignored",
            location = "Maadi, Cairo",
            ownedKitchen = OwnedKitchenSummaryDto(id = 3L, name = "Salma's Oven")
        )
        assertEquals(
            "Salma (@salma_eats) · Salma's Oven on tab5a\nHome baker\nMaadi, Cairo\ntab5a://profile/7\ntab5a. made with love for home chefs",
            ProfileFormatters.buildShareProfileText(vendorProfile)
        )

        val customerProfile = UserProfileDto(id = 8L, name = "Omar")
        assertEquals(
            "Omar on tab5a\ntab5a://profile/8\ntab5a. made with love for home chefs",
            ProfileFormatters.buildShareProfileText(customerProfile)
        )

        val publicProfile = PublicProfileDto(id = 9L, name = "Nada", handle = "nada_k", location = "Giza")
        assertEquals(
            "Nada (@nada_k) on tab5a\nGiza\ntab5a://profile/9\ntab5a. made with love for home chefs",
            ProfileFormatters.buildShareProfileText(publicProfile)
        )
    }

    @Test
    fun `formatEgp and formatMonthYear format earnings summary values`() {
        assertEquals("EGP 12,450", ProfileFormatters.formatEgp(12450.0))
        assertEquals("EGP 420.50", ProfileFormatters.formatEgp(420.5))
        assertEquals("Oct 2026", ProfileFormatters.formatMonthYear("2026-10-15T10:00:00Z", ZoneOffset.UTC))
        assertEquals("—", ProfileFormatters.formatMonthYear(null, ZoneOffset.UTC))
    }
}
