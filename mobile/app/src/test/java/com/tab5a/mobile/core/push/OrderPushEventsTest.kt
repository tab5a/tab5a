package com.tab5a.mobile.core.push

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// ORD-06 (TAB-329): reading a push's data
class OrderPushEventsTest {

    @Test
    fun `a push with a type and order id is read`() {
        assertEquals(OrderPush("NEW_ORDER", 1042L), OrderPushEvents.parse("NEW_ORDER", "1042"))
    }

    @Test
    fun `a bad order id still refreshes, without opening an order`() {
        assertEquals(OrderPush("ORDER_DELIVERED", null), OrderPushEvents.parse("ORDER_DELIVERED", "abc"))
    }

    @Test
    fun `an intent without a push type is ignored`() {
        assertNull(OrderPushEvents.parse(null, "1042"))
        assertNull(OrderPushEvents.parse(" ", "1042"))
    }
}
