package com.tab5a.mobile.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// CART-05: the backend answers PLACED (or later) once checkout went through; PAID / CONFIRMED are gone
class OrderStatusesTest {

    @Test
    fun placedAndLaterStatusesCountAsPlaced() {
        listOf("PLACED", "PREPARING", "READY", "OUT_FOR_DELIVERY", "DELIVERED", "placed").forEach {
            assertTrue(it, OrderStatuses.isPlaced(it))
        }
    }

    @Test
    fun unfinishedOrStoppedOrdersAreNotPlaced() {
        listOf("PENDING", "CANCELLED", "REJECTED", "EXPIRED", "REFUSED", "PAID", "CONFIRMED", "").forEach {
            assertFalse(it, OrderStatuses.isPlaced(it))
        }
        assertFalse(OrderStatuses.isPlaced(null))
    }
}
