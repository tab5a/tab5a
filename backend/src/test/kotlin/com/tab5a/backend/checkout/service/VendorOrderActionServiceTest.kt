package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.dto.VendorOrderResponse
import com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.OrderStatusHistory
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.ceil

// ORD-03 (TAB-316): the vendor accepts or rejects a new order
class VendorOrderActionServiceTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private lateinit var orderRepository: OrderRepository
    private lateinit var historyRepository: OrderStatusHistoryRepository
    private lateinit var notifier: OrderNotifier
    private lateinit var vendorOrderService: VendorOrderService
    private lateinit var service: VendorOrderActionService
    private val history = slot<OrderStatusHistory>()

    private val kitchen = Kitchen(
        id = 1L, ownerUserId = 20L, name = "Mama's Kitchen", phoneNumber = "+201001112233",
        neighborhoodArea = "Sidi Gaber", primaryCategory = "SAVORY_HOME_FEASTS",
        latitude = BigDecimal("31.2001"), longitude = BigDecimal("29.9187")
    )

    @BeforeEach
    fun setUp() {
        orderRepository = mockk()
        historyRepository = mockk()
        notifier = mockk(relaxed = true)
        vendorOrderService = mockk()
        val kitchenRepository = mockk<KitchenRepository>()
        every { kitchenRepository.findByOwnerUserId(20L) } returns kitchen
        every { orderRepository.saveAndFlush(any()) } answers { firstArg() }
        every { orderRepository.save(any()) } answers { firstArg() }
        every { historyRepository.save(capture(history)) } answers { firstArg() }
        every { vendorOrderService.toResponse(any(), any()) } returns mockk<VendorOrderResponse>()
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        service = VendorOrderActionService(
            orderRepository, OrderStatusService(orderRepository, historyRepository, clock), kitchenRepository,
            DeliveryQuoteCalculator(), OrderRefunds(SimulatedPaymentGateway()), notifier, vendorOrderService, clock
        )
    }

    private fun newOrder(
        status: OrderStatus = OrderStatus.PLACED,
        sentToKitchenAt: Instant = now.minusSeconds(60),
        paymentStatus: PaymentStatus = PaymentStatus.PENDING
    ) = Order(
        id = 7L, userId = 1L, vendorId = 20L, status = status,
        subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("405.00"),
        paymentMethodId = if (paymentStatus == PaymentStatus.PAID) "card" else "cod",
        phone = "+201065894432", address = "Smouha", estimatedDeliveryMinutes = 45,
        deliveryLat = 31.2156, deliveryLng = 29.9553,
        sentToKitchenAt = sentToKitchenAt, acceptDeadline = sentToKitchenAt.plusSeconds(300), paymentStatus = paymentStatus
    ).also { every { orderRepository.findByIdAndVendorIdForUpdate(7L, 20L) } returns it }

    private fun conflict(block: () -> Unit) = assertThrows<OrderApiException>(block).also {
        assertEquals(HttpStatus.CONFLICT, it.status)
        assertEquals("ORDER_STATUS_CHANGED", it.code)
    }

    @Test
    fun `accepting promises it by now + prep + 3 min per km`() {
        val order = newOrder()

        service.accept(20L, 7L, 40)

        val km = DeliveryQuoteCalculator().quote(kitchen, 31.2156, 29.9553).distanceKm!!.toDouble()
        val travel = ceil(km * 3).toLong()
        assertEquals(OrderStatus.PREPARING, order.status)
        assertEquals(now, order.acceptedAt)
        assertEquals(now.plusSeconds((40 + travel) * 60), order.promisedAt)
        assertEquals(OrderActor.VENDOR, history.captured.changedByType)
        assertEquals(20L, history.captured.changedByUserId)
        verify { notifier.accepted(order) }
    }

    @Test
    fun `prep time must be 5 to 600 minutes`() {
        newOrder()
        listOf(null, 4, 601).forEach { prep ->
            val ex = assertThrows<OrderApiException> { service.accept(20L, 7L, prep) }
            assertEquals("INVALID_PREP_TIME", ex.code)
        }
    }

    @Test
    fun `an order still in the customer's grace period can't be answered`() {
        newOrder(sentToKitchenAt = now.plusSeconds(30))
        val ex = assertThrows<ResponseStatusException> { service.accept(20L, 7L, 30) }
        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `another kitchen's order is not found`() {
        every { orderRepository.findByIdAndVendorIdForUpdate(7L, 21L) } returns null
        val ex = assertThrows<ResponseStatusException> { service.reject(21L, 7L, "TOO_BUSY", null) }
        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `accept loses to the expiry job that got the order first`() {
        newOrder(status = OrderStatus.EXPIRED)
        val ex = conflict { service.accept(20L, 7L, 30) }
        assertEquals("EXPIRED", ex.details["currentStatus"])
    }

    @Test
    fun `accept after the deadline loses even before the job runs`() {
        val order = newOrder(sentToKitchenAt = now.minusSeconds(300))
        conflict { service.accept(20L, 7L, 30) }
        assertEquals(OrderStatus.PLACED, order.status)
    }

    @Test
    fun `a second answer to the same order loses`() {
        newOrder(status = OrderStatus.PREPARING)
        conflict { service.reject(20L, 7L, "TOO_BUSY", null) }
    }

    @Test
    fun `rejecting a paid online order refunds it`() {
        val order = newOrder(paymentStatus = PaymentStatus.PAID)

        service.reject(20L, 7L, "out_of_ingredient", null)

        assertEquals(OrderStatus.REJECTED, order.status)
        assertEquals(PaymentStatus.REFUNDED, order.paymentStatus)
        assertEquals("OUT_OF_INGREDIENT", order.reasonCode)
        verify { notifier.rejected(order) }
    }

    @Test
    fun `rejecting a cash order needs no refund`() {
        val order = newOrder()
        service.reject(20L, 7L, "TOO_BUSY", null)
        assertEquals(PaymentStatus.PENDING, order.paymentStatus)
    }

    @Test
    fun `a reason is required and Other needs a note`() {
        newOrder()
        assertEquals("INVALID_REASON", assertThrows<OrderApiException> { service.reject(20L, 7L, null, null) }.code)
        assertEquals("INVALID_REASON", assertThrows<OrderApiException> { service.reject(20L, 7L, "BORED", null) }.code)
        assertEquals("NOTE_REQUIRED", assertThrows<OrderApiException> { service.reject(20L, 7L, "OTHER", "  ") }.code)

        service.reject(20L, 7L, "OTHER", " Oven broke ")
        assertEquals("Oven broke", history.captured.reasonNote)
    }

    // ORD-04 (TAB-319 / TAB-320): moving an accepted order along

    private fun acceptedOrder(status: OrderStatus, paymentStatus: PaymentStatus = PaymentStatus.PENDING) =
        newOrder(status = status, sentToKitchenAt = now.minusSeconds(1800), paymentStatus = paymentStatus)
            .apply { promisedAt = now.plusSeconds(600) }

    @Test
    fun `each step moves the order one status along`() {
        val order = acceptedOrder(OrderStatus.PREPARING)

        service.markReady(20L, 7L)
        assertEquals(OrderStatus.READY, order.status)
        service.markOutForDelivery(20L, 7L)
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, order.status)
        service.markDelivered(20L, 7L)
        assertEquals(OrderStatus.DELIVERED, order.status)

        assertEquals(OrderActor.VENDOR, history.captured.changedByType)
        verify(exactly = 3) { notifier.statusChanged(order) }
    }

    @Test
    fun `delivering a cash order marks it paid and records when`() {
        val order = acceptedOrder(OrderStatus.OUT_FOR_DELIVERY)

        service.markDelivered(20L, 7L)

        assertEquals(now, order.deliveredAt)
        assertEquals(PaymentStatus.PAID, order.paymentStatus)
    }

    @Test
    fun `a step out of order gets 409`() {
        acceptedOrder(OrderStatus.PREPARING)
        assertEquals("PREPARING", conflict { service.markOutForDelivery(20L, 7L) }.details["currentStatus"])
        conflict { service.markDelivered(20L, 7L) }
        conflict { service.markRefused(20L, 7L, "CUSTOMER_REFUSED", null) }

        acceptedOrder(OrderStatus.DELIVERED)
        conflict { service.markReady(20L, 7L) }
    }

    @Test
    fun `another kitchen's order can't be moved`() {
        every { orderRepository.findByIdAndVendorIdForUpdate(7L, 21L) } returns null
        val ex = assertThrows<ResponseStatusException> { service.markReady(21L, 7L) }
        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `a refused order keeps its reason and a paid one is not refunded automatically`() {
        val order = acceptedOrder(OrderStatus.OUT_FOR_DELIVERY, PaymentStatus.PAID)

        service.markRefused(20L, 7L, "CUSTOMER_UNREACHABLE", null)

        assertEquals(OrderStatus.REFUSED, order.status)
        assertEquals("CUSTOMER_UNREACHABLE", order.reasonCode)
        assertEquals(PaymentStatus.PAID, order.paymentStatus)
    }

    @Test
    fun `refused takes only its own reasons`() {
        acceptedOrder(OrderStatus.OUT_FOR_DELIVERY)
        assertEquals("INVALID_REASON", assertThrows<OrderApiException> { service.markRefused(20L, 7L, "TOO_BUSY", null) }.code)
        assertEquals("NOTE_REQUIRED", assertThrows<OrderApiException> { service.markRefused(20L, 7L, "OTHER", null) }.code)
    }

    @Test
    fun `cancelling a paid order the kitchen accepted refunds it in full`() {
        val order = acceptedOrder(OrderStatus.READY, PaymentStatus.PAID)

        service.cancel(20L, 7L, "KITCHEN_PROBLEM", null)

        assertEquals(OrderStatus.CANCELLED, order.status)
        assertEquals(OrderActor.VENDOR, order.cancelledBy)
        assertEquals(PaymentStatus.REFUNDED, order.paymentStatus)
        assertEquals("KITCHEN_PROBLEM", order.reasonCode)
    }

    @Test
    fun `only preparing and ready orders can be cancelled`() {
        newOrder(status = OrderStatus.PLACED)
        conflict { service.cancel(20L, 7L, "KITCHEN_PROBLEM", null) }
        acceptedOrder(OrderStatus.OUT_FOR_DELIVERY)
        conflict { service.cancel(20L, 7L, "KITCHEN_PROBLEM", null) }
    }

    @Test
    fun `cancel takes only its own reasons`() {
        acceptedOrder(OrderStatus.PREPARING)
        assertEquals("INVALID_REASON", assertThrows<OrderApiException> { service.cancel(20L, 7L, "TOO_BUSY", null) }.code)
    }

    @Test
    fun `adding time pushes the promised time back and tells the customer`() {
        val order = acceptedOrder(OrderStatus.PREPARING)

        service.extendEta(20L, 7L, 15)
        assertEquals(now.plusSeconds(600 + 900), order.promisedAt)

        order.status = OrderStatus.READY
        service.extendEta(20L, 7L, 10)
        assertEquals(now.plusSeconds(600 + 900 + 600), order.promisedAt)
        verify(exactly = 2) { notifier.etaChanged(order) }
    }

    @Test
    fun `time can only be added in the kitchen and in 10, 15 or 30 minute steps`() {
        acceptedOrder(OrderStatus.OUT_FOR_DELIVERY)
        conflict { service.extendEta(20L, 7L, 10) }

        acceptedOrder(OrderStatus.PREPARING)
        listOf(null, 5, 20, 60).forEach { minutes ->
            assertEquals("INVALID_EXTRA_MINUTES", assertThrows<OrderApiException> { service.extendEta(20L, 7L, minutes) }.code)
        }
    }
}
