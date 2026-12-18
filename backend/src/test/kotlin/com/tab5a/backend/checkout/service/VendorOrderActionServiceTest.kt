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
}
