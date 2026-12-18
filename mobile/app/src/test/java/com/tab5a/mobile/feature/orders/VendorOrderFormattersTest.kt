package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

// ORD-02 (TAB-315): card text and timers
class VendorOrderFormattersTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private fun at(secondsFromNow: Long) = now.plusSeconds(secondsFromNow).toString()

    @Test
    fun `elapsed time since the order reached the kitchen`() {
        assertEquals("Just now", VendorOrderFormatters.elapsed(at(-30), now))
        assertEquals("5 min ago", VendorOrderFormatters.elapsed(at(-300), now))
        assertEquals("1 h 12 min ago", VendorOrderFormatters.elapsed(at(-4320), now))
        assertEquals("", VendorOrderFormatters.elapsed(null, now))
    }

    @Test
    fun `a new order counts down to its accept deadline`() {
        val order = VendorOrderDto(id = 1, status = "PLACED", acceptDeadline = at(245))
        assertEquals(OrderTimer("Accept within 4:05", TimerTone.NORMAL), VendorOrderFormatters.timer(order, now))
        assertEquals(TimerTone.SOON, VendorOrderFormatters.timer(order.copy(acceptDeadline = at(90)), now)?.tone)
        assertEquals(OrderTimer("Accept time is up", TimerTone.LATE), VendorOrderFormatters.timer(order.copy(acceptDeadline = at(-1)), now))
    }

    @Test
    fun `an accepted order turns amber within 10 minutes and red when late`() {
        val order = VendorOrderDto(id = 1, status = "PREPARING", promisedAt = at(1800))
        assertEquals(OrderTimer("Due in 30 min", TimerTone.NORMAL), VendorOrderFormatters.timer(order, now))
        assertEquals(OrderTimer("Due in 10 min", TimerTone.SOON), VendorOrderFormatters.timer(order.copy(promisedAt = at(600)), now))
        assertEquals(OrderTimer("3 min late", TimerTone.LATE), VendorOrderFormatters.timer(order.copy(promisedAt = at(-150)), now))
        assertNull(VendorOrderFormatters.timer(order.copy(promisedAt = null), now))
    }

    @Test
    fun `cash orders say how much to collect`() {
        val cash = VendorOrderDto(id = 1, status = "PLACED", paymentMethodId = "cod", total = 405.0, collectAmount = 405.0)
        val card = cash.copy(paymentMethodId = "card", collectAmount = null)
        assertEquals("Cash on delivery · Collect 405 EGP", VendorOrderFormatters.payment(cash))
        assertEquals("Paid by card · 405 EGP", VendorOrderFormatters.payment(card))
    }

    @Test
    fun `delivery shows the address and distance`() {
        val order = VendorOrderDto(id = 1, status = "PLACED", address = "Smouha", buildingFloor = "Bldg 4, floor 2", distanceKm = 2.4)
        assertEquals("Smouha, Bldg 4, floor 2 · 2.4 km", VendorOrderFormatters.destination(order))
        assertEquals("Smouha", VendorOrderFormatters.destination(order.copy(buildingFloor = null, distanceKm = null)))
    }

    @Test
    fun `the header says what customers see and why`() {
        assertEquals("Open · taking orders", VendorOrderFormatters.availability(VendorKitchenAvailabilityDto("OPEN", "OPEN")))
        assertEquals(
            "Busy until 8:30 PM",
            VendorOrderFormatters.availability(VendorKitchenAvailabilityDto("BUSY", "BUSY", busyUntil = "2026-12-18T18:30:00Z"))
        )
        assertEquals(
            "Closed: outside your hours (opens 9:00 AM)",
            VendorOrderFormatters.availability(
                VendorKitchenAvailabilityDto("OPEN", "CLOSED", closedReason = "OUTSIDE_HOURS", opensAt = "09:00")
            )
        )
        assertEquals(
            "Closed · not taking orders",
            VendorOrderFormatters.availability(VendorKitchenAvailabilityDto("CLOSED", "CLOSED", closedReason = "CLOSED_BY_VENDOR"))
        )
    }
}
