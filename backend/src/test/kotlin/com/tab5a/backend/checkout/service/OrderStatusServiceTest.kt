package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.OrderStatus.CANCELLED
import com.tab5a.backend.checkout.model.OrderStatus.DELIVERED
import com.tab5a.backend.checkout.model.OrderStatus.EXPIRED
import com.tab5a.backend.checkout.model.OrderStatus.OUT_FOR_DELIVERY
import com.tab5a.backend.checkout.model.OrderStatus.PENDING
import com.tab5a.backend.checkout.model.OrderStatus.PLACED
import com.tab5a.backend.checkout.model.OrderStatus.PREPARING
import com.tab5a.backend.checkout.model.OrderStatus.READY
import com.tab5a.backend.checkout.model.OrderStatus.REFUSED
import com.tab5a.backend.checkout.model.OrderStatus.REJECTED
import com.tab5a.backend.checkout.model.OrderStatusHistory
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.common.GlobalExceptionHandler
import com.tab5a.backend.common.OrderApiException
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

// CART-05 (TAB-304): the allowed status moves and the one service that makes them
class OrderStatusServiceTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private lateinit var orderRepository: OrderRepository
    private lateinit var historyRepository: OrderStatusHistoryRepository
    private lateinit var service: OrderStatusService
    private val savedHistory = slot<OrderStatusHistory>()

    @BeforeEach
    fun setUp() {
        orderRepository = mockk()
        historyRepository = mockk()
        every { orderRepository.saveAndFlush(any()) } answers { firstArg() }
        every { historyRepository.save(capture(savedHistory)) } answers { firstArg() }
        service = OrderStatusService(orderRepository, historyRepository, Clock.fixed(now, ZoneOffset.UTC))
    }

    private fun order(status: OrderStatus) = Order(
        id = 55L, userId = 1L, vendorId = 20L, status = status,
        subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("405.00"),
        paymentMethodId = "cod", phone = "+201065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 45
    )

    @Test
    fun `the flow goes forward one step at a time`() {
        val happyPath = listOf(PENDING, PLACED, PREPARING, READY, OUT_FOR_DELIVERY, DELIVERED)
        happyPath.zipWithNext().forEach { (from, to) -> assertTrue(from.canMoveTo(to), "$from -> $to") }

        assertFalse(PLACED.canMoveTo(READY), "no skipping")
        assertFalse(READY.canMoveTo(PREPARING), "no going back")
        assertFalse(PENDING.canMoveTo(PREPARING), "the kitchen never sees an unfinished checkout")
    }

    @Test
    fun `reject and expire only happen before the kitchen accepts, refuse only at the door`() {
        assertTrue(PLACED.canMoveTo(REJECTED))
        assertTrue(PLACED.canMoveTo(EXPIRED))
        assertFalse(PREPARING.canMoveTo(REJECTED))
        assertFalse(PREPARING.canMoveTo(EXPIRED))
        assertTrue(OUT_FOR_DELIVERY.canMoveTo(REFUSED))
        assertFalse(READY.canMoveTo(REFUSED))
        assertFalse(OUT_FOR_DELIVERY.canMoveTo(CANCELLED))
    }

    @Test
    fun `final statuses go nowhere`() {
        listOf(DELIVERED, REJECTED, EXPIRED, CANCELLED, REFUSED).forEach { status ->
            assertTrue(status.isFinal, "$status")
            OrderStatus.entries.forEach { next -> assertFalse(status.canMoveTo(next), "$status -> $next") }
        }
        assertFalse(PLACED.isFinal)
    }

    @Test
    fun `move changes the status, saves the order and writes the history row`() {
        val order = order(PLACED)

        service.move(order, PREPARING, OrderActor.VENDOR, actorUserId = 20L)

        assertEquals(PREPARING, order.status)
        assertEquals(now, order.updatedAt)
        verify(exactly = 1) { orderRepository.saveAndFlush(order) }
        with(savedHistory.captured) {
            assertEquals(55L, orderId)
            assertEquals(PLACED, fromStatus)
            assertEquals(PREPARING, toStatus)
            assertEquals(OrderActor.VENDOR, changedByType)
            assertEquals(20L, changedByUserId)
            assertEquals(now, changedAt)
        }
        assertNull(order.cancelledBy)
    }

    @Test
    fun `a cancel keeps the reason and who cancelled`() {
        val order = order(PLACED)

        service.move(order, CANCELLED, OrderActor.CUSTOMER, actorUserId = 1L, reasonCode = "CUSTOMER_REQUEST")

        assertEquals(OrderActor.CUSTOMER, order.cancelledBy)
        assertEquals("CUSTOMER_REQUEST", order.reasonCode)
        assertEquals("CUSTOMER_REQUEST", savedHistory.captured.reasonCode)
    }

    @Test
    fun `a move that is no longer allowed fails with ORDER_STATUS_CHANGED and saves nothing`() {
        // e.g. the customer cancelled a moment before the kitchen pressed Accept
        val order = order(CANCELLED)

        val ex = assertThrows<OrderApiException> { service.move(order, PREPARING, OrderActor.VENDOR, 20L) }

        assertEquals(HttpStatus.CONFLICT, ex.status)
        assertEquals("ORDER_STATUS_CHANGED", ex.code)
        assertEquals(CANCELLED, order.status)
        verify(exactly = 0) { orderRepository.saveAndFlush(any()) }
        verify(exactly = 0) { historyRepository.save(any()) }

        val body = GlobalExceptionHandler().handleOrderApiException(ex)
        assertEquals(HttpStatus.CONFLICT, body.statusCode)
        assertEquals("ORDER_STATUS_CHANGED", body.body?.get("code"))
        assertEquals("CANCELLED", body.body?.get("currentStatus"))
    }
}
