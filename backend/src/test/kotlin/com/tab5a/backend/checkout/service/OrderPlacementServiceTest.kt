package com.tab5a.backend.checkout.service

import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.OrderStatusHistory
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.config.OrderProperties
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

// CART-05 (TAB-306): handing a finished checkout to the kitchen
class OrderPlacementServiceTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private lateinit var orderRepository: OrderRepository
    private lateinit var historyRepository: OrderStatusHistoryRepository
    private lateinit var cartRepository: CartRepository
    private lateinit var service: OrderPlacementService
    private val history = slot<OrderStatusHistory>()

    @BeforeEach
    fun setUp() {
        orderRepository = mockk()
        historyRepository = mockk()
        cartRepository = mockk()
        every { orderRepository.saveAndFlush(any()) } answers { firstArg() }
        every { orderRepository.save(any()) } answers { firstArg() }
        every { historyRepository.save(capture(history)) } answers { firstArg() }
        every { cartRepository.deleteByUserId(1L) } just runs
        service = OrderPlacementService(
            orderRepository,
            OrderStatusService(orderRepository, historyRepository, Clock.fixed(now, ZoneOffset.UTC)),
            cartRepository,
            OrderProperties(),
            OrderRefunds(com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway()),
            Clock.fixed(now, ZoneOffset.UTC)
        )
    }

    private fun pendingOrder() = Order(
        id = 55L, userId = 1L, vendorId = 20L, status = OrderStatus.PENDING,
        subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("405.00"),
        paymentMethodId = "cod", phone = "+201065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 45
    )

    @Test
    fun `cash order is placed unpaid, reaches the kitchen after the grace period, and the cart is cleared`() {
        val order = pendingOrder()

        service.place(order, PaymentStatus.PENDING, OrderActor.CUSTOMER, actorUserId = 1L)

        assertEquals(OrderStatus.PLACED, order.status)
        assertEquals(PaymentStatus.PENDING, order.paymentStatus)
        assertEquals(now, order.placedAt)
        assertEquals(now.plus(Duration.ofMinutes(2)), order.sentToKitchenAt)
        assertEquals(now.plus(Duration.ofMinutes(7)), order.acceptDeadline)
        verify(exactly = 1) { cartRepository.deleteByUserId(1L) }
        with(history.captured) {
            assertEquals(OrderStatus.PENDING, fromStatus)
            assertEquals(OrderStatus.PLACED, toStatus)
            assertEquals(OrderActor.CUSTOMER, changedByType)
            assertEquals(1L, changedByUserId)
            assertEquals(now, changedAt)
        }
    }

    @Test
    fun `commission is the configured share of the subtotal, not the delivery fee`() {
        val order = pendingOrder()

        service.place(order, PaymentStatus.PAID, OrderActor.CUSTOMER, 1L)

        assertEquals(BigDecimal("38.00"), order.commissionAmount)
    }

    @Test
    fun `timers and commission follow the config`() {
        val custom = OrderPlacementService(
            orderRepository, OrderStatusService(orderRepository, historyRepository), cartRepository,
            OrderProperties(gracePeriod = Duration.ofMinutes(1), acceptWindow = Duration.ofMinutes(10), commissionRate = BigDecimal("0.15")),
            OrderRefunds(com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway()),
            Clock.fixed(now, ZoneOffset.UTC)
        )
        val order = pendingOrder()

        custom.place(order, PaymentStatus.PAID, OrderActor.SYSTEM)

        assertEquals(now.plus(Duration.ofMinutes(1)), order.sentToKitchenAt)
        assertEquals(now.plus(Duration.ofMinutes(11)), order.acceptDeadline)
        assertEquals(BigDecimal("57.00"), order.commissionAmount)
    }

    @Test
    fun `paid online by the webhook is recorded as a system move`() {
        val order = pendingOrder()

        service.place(order, PaymentStatus.PAID, OrderActor.SYSTEM)

        assertEquals(PaymentStatus.PAID, order.paymentStatus)
        assertEquals(OrderActor.SYSTEM, history.captured.changedByType)
        assertNull(history.captured.changedByUserId)
    }

    @Test
    fun `placing twice (webhook and a retry) changes nothing the second time`() {
        val order = pendingOrder()
        service.place(order, PaymentStatus.PAID, OrderActor.SYSTEM)
        val firstSentToKitchenAt = order.sentToKitchenAt

        val later = OrderPlacementService(
            orderRepository, OrderStatusService(orderRepository, historyRepository), cartRepository,
            OrderProperties(), OrderRefunds(com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway()),
            Clock.fixed(now.plusSeconds(30), ZoneOffset.UTC)
        )
        later.place(order, PaymentStatus.PAID, OrderActor.CUSTOMER, 1L)

        assertEquals(firstSentToKitchenAt, order.sentToKitchenAt)
        verify(exactly = 1) { historyRepository.save(any()) }
        verify(exactly = 1) { cartRepository.deleteByUserId(1L) }
    }

    @Test
    fun `a failed online payment leaves the order PENDING for a retry`() {
        val order = pendingOrder()

        service.recordFailedPayment(order)

        assertEquals(OrderStatus.PENDING, order.status)
        assertEquals(PaymentStatus.FAILED, order.paymentStatus)
        assertNull(order.placedAt)
        verify(exactly = 0) { historyRepository.save(any()) }
        verify(exactly = 0) { cartRepository.deleteByUserId(any()) }
    }

    @Test
    fun `a late failure doesn't touch an order that was already placed`() {
        val order = pendingOrder()
        service.place(order, PaymentStatus.PAID, OrderActor.SYSTEM)

        service.recordFailedPayment(order)

        assertEquals(OrderStatus.PLACED, order.status)
        assertEquals(PaymentStatus.PAID, order.paymentStatus)
    }

    @Test
    fun `a payment that lands after the checkout timed out is refunded and the order stays cancelled`() {
        val order = pendingOrder().apply { status = OrderStatus.CANCELLED }

        service.place(order, PaymentStatus.PAID, OrderActor.SYSTEM)

        assertEquals(OrderStatus.CANCELLED, order.status)
        assertEquals(PaymentStatus.REFUNDED, order.paymentStatus)
        verify(exactly = 0) { cartRepository.deleteByUserId(any()) }
    }
}
