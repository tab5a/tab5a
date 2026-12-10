package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.core.network.MenuSectionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class MenuOffersTest {

    private val now = Instant.parse("2026-12-10T12:00:00Z")

    private fun dish(id: Long, price: Double = 145.0, offer: Double? = null, endsAt: String? = null) =
        CustomerMenuItemDto(id = id, name = "Dish $id", price = price, offerPrice = offer, offerEndsAt = endsAt)

    @Test
    fun `reads the server's UTC end time and ignores bad values`() {
        assertEquals(Instant.parse("2026-12-11T18:00:00Z"), MenuOffers.parseEndsAt("2026-12-11T18:00:00Z"))
        assertNull(MenuOffers.parseEndsAt(null))
        assertNull(MenuOffers.parseEndsAt("tomorrow"))
    }

    @Test
    fun `ends-in label shows hours and minutes, rounding minutes up`() {
        assertEquals("Ends in 04h 22m", MenuOffers.endsInLabel(now.plus(Duration.ofMinutes(4 * 60 + 22)), now))
        assertEquals("Ends in 00h 01m", MenuOffers.endsInLabel(now.plusSeconds(5), now))
        assertEquals("Ends in 00h 02m", MenuOffers.endsInLabel(now.plusSeconds(61), now))
    }

    @Test
    fun `ends-in label switches to days after 24 hours`() {
        assertEquals("Ends in 2d 05h", MenuOffers.endsInLabel(now.plus(Duration.ofHours(53)), now))
    }

    @Test
    fun `no label without an end time or once it has passed`() {
        assertNull(MenuOffers.endsInLabel(null, now))
        assertNull(MenuOffers.endsInLabel(now, now))
        assertNull(MenuOffers.endsInLabel(now.minusSeconds(1), now))
    }

    @Test
    fun `discount is a rounded percentage only for a real offer`() {
        assertEquals(21, MenuOffers.discountPercent(dish(1, 145.0, 115.0)))
        assertNull(MenuOffers.discountPercent(dish(1, 145.0, null)))
        assertNull(MenuOffers.discountPercent(dish(1, 145.0, 145.0)))
        assertTrue(MenuOffers.hasOffer(dish(1, 145.0, 100.0)))
        assertFalse(MenuOffers.hasOffer(dish(1, 145.0, 150.0)))
    }

    @Test
    fun `next expiry is the soonest future end across the menu`() {
        val menu = KitchenMenuDto(
            kitchenId = 7L,
            sections = listOf(
                MenuSectionDto("offers", "Offers", listOf(dish(1, offer = 100.0, endsAt = "2026-12-10T15:00:00Z"))),
                MenuSectionDto(
                    "Desserts", "Desserts",
                    listOf(
                        dish(2, offer = 50.0, endsAt = "2026-12-10T13:30:00Z"),
                        dish(3, offer = 50.0, endsAt = "2026-12-10T11:00:00Z"), // already ended
                        dish(4, offer = 50.0)
                    )
                )
            )
        )
        assertEquals(Instant.parse("2026-12-10T13:30:00Z"), MenuOffers.nextExpiry(menu, now))
        assertNull(MenuOffers.nextExpiry(null, now))
    }

    @Test
    fun `offer count comes from the offers section`() {
        val sections = listOf(
            MenuSectionDto("offers", "Offers", listOf(dish(1), dish(2))),
            MenuSectionDto("Desserts", "Desserts", listOf(dish(3)))
        )
        assertEquals(2, MenuOffers.offerCount(sections))
        assertEquals(0, MenuOffers.offerCount(sections.drop(1)))
    }
}
