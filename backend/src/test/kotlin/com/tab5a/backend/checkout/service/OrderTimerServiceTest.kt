package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.config.OrderProperties
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

// ORD-03 (TAB-317): release, expire and clean up orders on a timer
class OrderTimerServiceTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private lateinit var orderRepository: OrderRepository
    private lateinit var notifier: OrderNotifier
    private lateinit var service: OrderTimerService

    @BeforeEach
    fun setUp() {
        orderRepository = mockk()
        notifier = mockk(relaxed = true)
        val historyRepository = mockk<OrderStatusHistoryRepository>()
        every { orderRepository.saveAndFlush(any()) } answers { firstArg() }
        every { orderRepository.save(any()) } answers { firstArg() }
        every { historyRepository.save(any()) } answers { firstArg() }
        every { orderRepository.findIdsToRelease(now) } returns emptyList()
        every { orderRepository.findIdsToExpire(now) } returns emptyList()
        every { orderRepository.findIdsOfUnfinishedCheckouts(now.minusSeconds(900)) } returns emptyList()
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        service = OrderTimerService(
            orderRepository, OrderStatusService(orderRepository, historyRepository, clock),
            OrderRefunds(SimulatedPaymentGateway()), notifier, OrderProperties(),
            TransactionTemplate(mockk<PlatformTransactionManager>(relaxed = true)), clock
        )
    }

    private fun order(
        id: Long,
        status: OrderStatus,
        sentToKitchenAt: Instant? = null,
        paymentStatus: PaymentStatus = PaymentStatus.PENDING,
        createdAt: Instant = now.minusSeconds(600)
    ) = Order(
        id = id, userId = 1L, vendorId = 20L, status = status,
        subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("405.00"),
        paymentMethodId = "card", phone = "+201065894432", address = "Smouha", estimatedDeliveryMinutes = 45,
        sentToKitchenAt = sentToKitchenAt, acceptDeadline = sentToKitchenAt?.plusSeconds(300),
        paymentStatus = paymentStatus, createdAt = createdAt
    ).also { every { orderRepository.findByIdForUpdate(id) } returns it }

    @Test
    fun `an order whose grace period is over reaches the vendor once`() {
        val order = order(1L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(10))
        every { orderRepository.findIdsToRelease(now) } returns listOf(1L)

        assertEquals(1, service.releaseDue(now))
        assertEquals(now, order.vendorNotifiedAt)
        verify(exactly = 1) { notifier.newOrderForVendor(order) }

        // a second, overlapping run finds it already released
        assertEquals(0, service.releaseDue(now))
        verify(exactly = 1) { notifier.newOrderForVendor(order) }
    }

    @Test
    fun `an unanswered order expires and a paid one is refunded`() {
        val paid = order(1L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(300), paymentStatus = PaymentStatus.PAID)
        val cash = order(2L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(400))
        every { orderRepository.findIdsToExpire(now) } returns listOf(1L, 2L)

        assertEquals(2, service.expireDue(now))

        assertEquals(OrderStatus.EXPIRED, paid.status)
        assertEquals(PaymentStatus.REFUNDED, paid.paymentStatus)
        assertEquals(OrderTimerService.ACCEPT_TIMEOUT, paid.reasonCode)
        assertEquals(OrderStatus.EXPIRED, cash.status)
        assertEquals(PaymentStatus.PENDING, cash.paymentStatus)
        verify { notifier.expired(paid) }
    }

    @Test
    fun `an order the vendor accepted just before the lock is left alone`() {
        // listed as due, but the vendor's accept got the lock first
        val accepted = order(1L, OrderStatus.PREPARING, sentToKitchenAt = now.minusSeconds(300))
        every { orderRepository.findIdsToExpire(now) } returns listOf(1L)

        assertEquals(0, service.expireDue(now))
        assertEquals(OrderStatus.PREPARING, accepted.status)
        verify(exactly = 0) { notifier.expired(any()) }
    }

    @Test
    fun `a checkout left unfinished for 15 minutes is cancelled by the system`() {
        val stale = order(1L, OrderStatus.PENDING, createdAt = now.minusSeconds(901))
        every { orderRepository.findIdsOfUnfinishedCheckouts(now.minusSeconds(900)) } returns listOf(1L)

        assertEquals(1, service.cancelUnfinishedCheckouts(now))

        assertEquals(OrderStatus.CANCELLED, stale.status)
        assertEquals(OrderActor.SYSTEM, stale.cancelledBy)
        assertEquals(OrderTimerService.CHECKOUT_TIMEOUT, stale.reasonCode)
    }

    @Test
    fun `one failing order doesn't stop the others`() {
        every { orderRepository.findByIdForUpdate(1L) } throws RuntimeException("deadlock")
        val ok = order(2L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(300))
        every { orderRepository.findIdsToExpire(now) } returns listOf(1L, 2L)

        assertEquals(1, service.expireDue(now))
        assertEquals(OrderStatus.EXPIRED, ok.status)
    }

    @Test
    fun `an order that vanished is skipped`() {
        every { orderRepository.findByIdForUpdate(9L) } returns null
        every { orderRepository.findIdsToRelease(now) } returns listOf(9L)

        service.runOnce(now)

        verify(exactly = 0) { notifier.newOrderForVendor(any()) }
    }
}
