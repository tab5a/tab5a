package com.tab5a.backend.discovery.service

import com.tab5a.backend.menu.model.MenuItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant

class MenuOffersTest {

    private val now = Instant.parse("2026-12-10T12:00:00Z")

    private fun item(offerPrice: String?, endsAt: Instant? = null) = MenuItem(
        id = 1L,
        vendorId = 1L,
        name = "Molokhia",
        price = BigDecimal("145.00"),
        offerPrice = offerPrice?.let(::BigDecimal),
        offerEndsAt = endsAt
    )

    @Test
    fun `an offer ending later is active`() {
        val endsAt = now.plusSeconds(3600)
        assertEquals(ActiveOffer(BigDecimal("120.00"), endsAt), MenuOffers.activeOffer(item("120.00", endsAt), now))
    }

    @Test
    fun `an offer with no end time is active`() {
        assertEquals(ActiveOffer(BigDecimal("120.00"), null), MenuOffers.activeOffer(item("120.00"), now))
    }

    @Test
    fun `an offer that has ended is not active, including one ending exactly now`() {
        assertNull(MenuOffers.activeOffer(item("120.00", now.minusSeconds(1)), now))
        assertNull(MenuOffers.activeOffer(item("120.00", now), now))
    }

    @Test
    fun `an offer price that is not lower than the price is ignored`() {
        assertNull(MenuOffers.activeOffer(item("145.00"), now))
        assertNull(MenuOffers.activeOffer(item("150.00"), now))
    }

    @Test
    fun `no offer price means no offer`() {
        assertNull(MenuOffers.activeOffer(item(null, now.plusSeconds(60)), now))
    }
}
