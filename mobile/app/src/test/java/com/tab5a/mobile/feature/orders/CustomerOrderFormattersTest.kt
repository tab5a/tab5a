package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.CustomerOrderDetailDto
import com.tab5a.mobile.core.network.OrderStatusStepDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

// ORD-05 (TAB-325): tracking text, timeline and the cancel countdown
class CustomerOrderFormattersTest {

    private val now = Instant.parse("2026-12-18T18:00:00Z") // 8:00 PM in Cairo

    private fun order(status: String, vararg reached: Pair<String, String>) = CustomerOrderDetailDto(
        id = 55, status = status,
        sentToKitchenAt = now.plusSeconds(102).toString(),
        promisedAt = "2026-12-18T18:40:00Z",
        history = reached.map { OrderStatusStepDto(it.first, it.second) }
    )

    @Test
    fun `the headline follows the order`() {
        assertEquals("Sending to the kitchen…", CustomerOrderFormatters.headline(order("PLACED"), now))
        assertEquals("Waiting for the kitchen to accept", CustomerOrderFormatters.headline(order("PLACED"), now.plusSeconds(200)))
        assertEquals(
            "Your order is being prepared · arrives around 8:40 PM",
            CustomerOrderFormatters.headline(order("PREPARING"), now)
        )
        assertEquals("Ready, waiting for the driver · arrives around 8:40 PM", CustomerOrderFormatters.headline(order("READY"), now))
        assertEquals("Delivered", CustomerOrderFormatters.headline(order("DELIVERED"), now))
        assertEquals(
            "You cancelled this order",
            CustomerOrderFormatters.headline(order("CANCELLED").copy(cancelledBy = "CUSTOMER"), now)
        )
    }

    @Test
    fun `the cancel button counts down to the kitchen and then disappears`() {
        val placed = order("PLACED")
        assertEquals("Cancel · 1:42", CustomerOrderFormatters.cancelLabel(placed, now))
        assertEquals("Cancel · 0:01", CustomerOrderFormatters.cancelLabel(placed, now.plusMillis(101_500)))
        assertNull(CustomerOrderFormatters.cancelLabel(placed, now.plusSeconds(102)))
        assertNull(CustomerOrderFormatters.cancelLabel(order("PREPARING"), now))
    }

    @Test
    fun `the countdown follows the server's clock, not the phone's`() {
        val loaded = order("PLACED").copy(serverTime = now.toString())
        val phoneIsFiveMinutesBehind = now.minusSeconds(300)
        assertEquals(Duration.ofMinutes(5), CustomerOrderFormatters.serverOffset(loaded, phoneIsFiveMinutesBehind))
    }

    @Test
    fun `the timeline marks the steps reached with their times`() {
        val steps = CustomerOrderFormatters.timeline(
            order("PREPARING", "PLACED" to "2026-12-18T17:58:00Z", "PREPARING" to "2026-12-18T18:03:00Z")
        )
        assertEquals(listOf(true, true, false, false, false), steps.map { it.reached })
        assertEquals("7:58 PM", steps[0].at)
        assertEquals("8:03 PM", steps[1].at)
        assertNull(steps[2].at)
    }

    @Test
    fun `rejected, expired and refused orders say why, and a refund is mentioned`() {
        val rejected = order("REJECTED").copy(reasonCode = "TOO_BUSY", paymentStatus = "REFUNDED")
        assertEquals("The kitchen is too busy right now", CustomerOrderFormatters.reason(rejected))
        assertEquals("Your payment was refunded", CustomerOrderFormatters.refund(rejected))

        assertEquals("Oven broke", CustomerOrderFormatters.reason(order("CANCELLED").copy(reasonCode = "OTHER", reasonNote = "Oven broke")))
        assertEquals("The kitchen didn't answer in time", CustomerOrderFormatters.reason(order("EXPIRED").copy(reasonCode = "ACCEPT_TIMEOUT")))
        assertNull(CustomerOrderFormatters.reason(order("CANCELLED").copy(reasonCode = "CUSTOMER_REQUEST")))
        assertNull(CustomerOrderFormatters.reason(order("PREPARING")))
        assertNull(CustomerOrderFormatters.refund(order("DELIVERED")))
    }
}
