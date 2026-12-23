package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway
import com.tab5a.backend.checkout.model.CancellationReason
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderItem
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.OrderStatusHistory
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.menu.service.DailyBatchService
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.SliceImpl
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

// ORD-05 (TAB-322 / TAB-323): the customer's orders, tracking and the 2-minute cancel
class CustomerOrderServiceTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private lateinit var orderRepository: OrderRepository
    private lateinit var historyRepository: OrderStatusHistoryRepository
    private lateinit var dailyBatchService: DailyBatchService
    private lateinit var service: CustomerOrderService

    private val kitchen = Kitchen(
        id = 1L, ownerUserId = 20L, name = "Mama's Kitchen", phoneNumber = "+201001112233",
        neighborhoodArea = "Sidi Gaber", primaryCategory = "SAVORY_HOME_FEASTS"
    )

    @BeforeEach
    fun setUp() {
        orderRepository = mockk()
        historyRepository = mockk()
        dailyBatchService = mockk()
        val kitchenRepository = mockk<KitchenRepository>()
        every { kitchenRepository.findByOwnerUserId(20L) } returns kitchen
        every { kitchenRepository.findAllByOwnerUserIdIn(any()) } returns listOf(kitchen)
        every { orderRepository.saveAndFlush(any()) } answers { firstArg() }
        every { historyRepository.save(any()) } answers { firstArg() }
        every { historyRepository.findAllByOrderIdOrderByChangedAtAscIdAsc(any()) } returns emptyList()
        every { dailyBatchService.reconcileCancelledOrder(any(), any()) } just runs
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        service = CustomerOrderService(
            orderRepository, historyRepository, kitchenRepository,
            OrderStatusService(orderRepository, historyRepository, clock),
            OrderRefunds(SimulatedPaymentGateway()), dailyBatchService, clock
        )
    }

    /** Placed [placedSecondsAgo] ago; reaches the kitchen 2 minutes after placing. */
    private fun order(
        status: OrderStatus = OrderStatus.PLACED,
        placedSecondsAgo: Long = 60,
        paymentStatus: PaymentStatus = PaymentStatus.PENDING,
        id: Long = 55L
    ) = Order(
        id = id, userId = 1L, vendorId = 20L, status = status,
        subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("405.00"),
        paymentMethodId = if (paymentStatus == PaymentStatus.PENDING) "cod" else "card",
        phone = "+201065894432", address = "Smouha", estimatedDeliveryMinutes = 45,
        placedAt = now.minusSeconds(placedSecondsAgo),
        sentToKitchenAt = now.minusSeconds(placedSecondsAgo).plusSeconds(120),
        paymentStatus = paymentStatus
    ).also {
        it.items.add(
            OrderItem(order = it, menuItemId = 10L, menuItemName = "Mahshi Tray", quantity = 2,
                unitPrice = BigDecimal("190.00"), totalPrice = BigDecimal("380.00"))
        )
        every { orderRepository.findByIdAndUserIdForUpdate(id, 1L) } returns it
        every { orderRepository.findByIdAndUserId(id, 1L) } returns it
    }

    @Test
    fun `cancel at 1 59 is allowed, records who and why, and frees the daily portions`() {
        val order = order(placedSecondsAgo = 119)

        service.cancel(1L, 55L)

        assertEquals(OrderStatus.CANCELLED, order.status)
        assertEquals(OrderActor.CUSTOMER, order.cancelledBy)
        assertEquals("CUSTOMER_REQUEST", order.reasonCode)
        assertEquals(CancellationReason.CUSTOMER_REQUEST, order.cancellationReason)
        verify(exactly = 1) {
            historyRepository.save(match<OrderStatusHistory> {
                it.fromStatus == OrderStatus.PLACED && it.toStatus == OrderStatus.CANCELLED && it.changedByUserId == 1L
            })
        }
        verify(exactly = 1) { dailyBatchService.reconcileCancelledOrder(order, now) }
    }

    @Test
    fun `cancel at 2 01 is refused, even before the release job has run`() {
        val order = order(placedSecondsAgo = 121)

        val ex = assertThrows<OrderApiException> { service.cancel(1L, 55L) }

        assertEquals(HttpStatus.CONFLICT, ex.status)
        assertEquals("CANCEL_WINDOW_CLOSED", ex.code)
        assertEquals(OrderStatus.PLACED, order.status)
        verify(exactly = 0) { historyRepository.save(any()) }
    }

    @Test
    fun `an order the kitchen accepted can't be cancelled`() {
        order(status = OrderStatus.PREPARING, placedSecondsAgo = 600)
        assertEquals("CANCEL_WINDOW_CLOSED", assertThrows<OrderApiException> { service.cancel(1L, 55L) }.code)
    }

    @Test
    fun `cancelling a paid online order refunds it`() {
        val order = order(paymentStatus = PaymentStatus.PAID)

        service.cancel(1L, 55L)

        assertEquals(PaymentStatus.REFUNDED, order.paymentStatus)
    }

    @Test
    fun `an unfinished checkout can be cancelled, and cancelling twice changes nothing`() {
        val order = order(status = OrderStatus.PENDING).apply { placedAt = null; sentToKitchenAt = null }

        service.cancel(1L, 55L)
        service.cancel(1L, 55L)

        assertEquals(OrderStatus.CANCELLED, order.status)
        verify(exactly = 1) { historyRepository.save(any()) }
    }

    @Test
    fun `someone else's order is not found`() {
        every { orderRepository.findByIdAndUserIdForUpdate(55L, 2L) } returns null
        every { orderRepository.findByIdAndUserId(55L, 2L) } returns null

        assertEquals(HttpStatus.NOT_FOUND, assertThrows<ResponseStatusException> { service.cancel(2L, 55L) }.statusCode)
        assertEquals(HttpStatus.NOT_FOUND, assertThrows<ResponseStatusException> { service.getOrder(2L, 55L) }.statusCode)
    }

    @Test
    fun `the kitchen's phone shows only once it accepted the order`() {
        val order = order()
        assertNull(service.getOrder(1L, 55L).kitchenPhone)

        order.acceptedAt = now
        assertEquals("+201001112233", service.getOrder(1L, 55L).kitchenPhone)
    }

    @Test
    fun `tracking has the timeline, totals, countdown target and server time`() {
        val order = order()
        every { historyRepository.findAllByOrderIdOrderByChangedAtAscIdAsc(55L) } returns listOf(
            OrderStatusHistory(orderId = 55L, fromStatus = OrderStatus.PENDING, toStatus = OrderStatus.PLACED,
                changedByType = OrderActor.CUSTOMER, changedAt = now.minusSeconds(60))
        )

        val detail = service.getOrder(1L, 55L)

        assertEquals(listOf(OrderStatus.PLACED), detail.history.map { it.status })
        assertEquals(order.sentToKitchenAt, detail.sentToKitchenAt)
        assertEquals(now, detail.serverTime)
        assertEquals("Mahshi Tray", detail.items.single().name)
        assertEquals(BigDecimal("405.00"), detail.total)
        assertEquals("Mama's Kitchen", detail.kitchenName)
    }

    @Test
    fun `the list shows kitchen, item count and whether it's still active`() {
        val active = order(id = 1L)
        val done = order(status = OrderStatus.DELIVERED, id = 2L)
        every { orderRepository.findPlacedByUser(1L, CustomerOrderService.ACTIVE, PageRequest.of(0, 20)) } returns
            SliceImpl(listOf(active, done), PageRequest.of(0, 20), true)

        val page = service.listOrders(1L, 0, 20)

        assertEquals(listOf(true, false), page.items.map { it.active })
        assertEquals(2, page.items.first().itemCount)
        assertEquals("Mama's Kitchen", page.items.first().kitchenName)
        assertTrue(page.hasMore)
    }

    @Test
    fun `page size is kept between 1 and 50`() {
        every { orderRepository.findPlacedByUser(1L, any(), PageRequest.of(0, 50)) } returns SliceImpl(emptyList())

        val page = service.listOrders(1L, -3, 500)

        assertEquals(0, page.page)
        assertEquals(50, page.size)
        assertFalse(page.hasMore)
    }
}
