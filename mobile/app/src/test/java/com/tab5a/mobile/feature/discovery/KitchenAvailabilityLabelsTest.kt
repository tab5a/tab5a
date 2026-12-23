package com.tab5a.mobile.feature.discovery

import com.tab5a.mobile.core.network.KitchenAvailabilityDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// ORD-01 (TAB-311): the greyed-out kitchen badge and the checkout reason
class KitchenAvailabilityLabelsTest {

    @Test
    fun `an open kitchen, or one without availability, has no badge`() {
        assertTrue(KitchenAvailabilityLabels.isOpen(null))
        assertNull(KitchenAvailabilityLabels.badge(KitchenAvailabilityDto(status = "OPEN")))
        assertNull(KitchenAvailabilityLabels.checkoutReason(null, "Om Ali"))
    }

    @Test
    fun `closed by its hours says when it opens`() {
        val closed = KitchenAvailabilityDto(status = "CLOSED", closedReason = "OUTSIDE_HOURS", opensAt = "09:00")

        assertFalse(KitchenAvailabilityLabels.isOpen(closed))
        assertEquals("Closed · opens 9:00 AM", KitchenAvailabilityLabels.badge(closed))
        assertEquals(
            "Om Ali is closed and opens at 9:00 AM. You can order once it opens.",
            KitchenAvailabilityLabels.checkoutReason(closed, "Om Ali")
        )
    }

    @Test
    fun `busy says when it's back, in Cairo time`() {
        val busy = KitchenAvailabilityDto(status = "BUSY", busyUntil = "2026-12-18T18:30:00Z")

        assertEquals("Busy · back around 8:30 PM", KitchenAvailabilityLabels.badge(busy))
        assertEquals(
            "Om Ali is busy until 8:30 PM. You can order once it's back.",
            KitchenAvailabilityLabels.checkoutReason(busy, "Om Ali")
        )
    }

    @Test
    fun `without a time it just says closed or busy`() {
        val closed = KitchenAvailabilityDto(status = "CLOSED", closedReason = "CLOSED_BY_VENDOR")

        assertEquals("Closed", KitchenAvailabilityLabels.badge(closed))
        assertEquals("Busy", KitchenAvailabilityLabels.badge(KitchenAvailabilityDto(status = "BUSY")))
        assertEquals(
            "This kitchen is closed right now. You can order once it opens.",
            KitchenAvailabilityLabels.checkoutReason(closed, null)
        )
    }
}
