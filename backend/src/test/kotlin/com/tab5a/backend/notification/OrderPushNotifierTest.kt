package com.tab5a.backend.notification

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderItem
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.notification.service.OrderPushEvent
import com.tab5a.backend.notification.service.OrderPushNotifier
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.context.ApplicationEventPublisher
import java.math.BigDecimal
import java.time.Instant

// ORD-06 (TAB-327): what each push says and who gets it
class OrderPushNotifierTest {

    private lateinit var publisher: ApplicationEventPublisher
    private lateinit var notifier: OrderPushNotifier
    private val events = mutableListOf<OrderPushEvent>()

    @BeforeEach
    fun setUp() {
        publisher = mockk()
        every { publisher.publishEvent(any<Any>()) } answers { events += firstArg<OrderPushEvent>() }
        notifier = OrderPushNotifier(publisher)
    }

    private fun order(status: OrderStatus, paymentStatus: PaymentStatus = PaymentStatus.PENDING) = Order(
        id = 1042L, userId = 1L, vendorId = 20L, status = status,
        subtotal = BigDecimal("220.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("245.00"),
        paymentMethodId = "cod", phone = "+201065894432", address = "Smouha", estimatedDeliveryMinutes = 45,
        promisedAt = Instant.parse("2026-12-18T18:40:00Z"), paymentStatus = paymentStatus
    ).also {
        it.items.add(OrderItem(order = it, menuItemId = 1L, menuItemName = "Mahshi", quantity = 2,
            unitPrice = BigDecimal("80.00"), totalPrice = BigDecimal("160.00")))
        it.items.add(OrderItem(order = it, menuItemId = 2L, menuItemName = "Salad", quantity = 1,
            unitPrice = BigDecimal("60.00"), totalPrice = BigDecimal("60.00")))
    }

    @Test
    fun `the vendor hears about a new order on the loud channel`() {
        notifier.newOrderForVendor(order(OrderStatus.PLACED))

        val event = events.single()
        assertEquals(20L, event.userId)
        assertEquals("New order #1042", event.message.title)
        assertEquals("3 items · 245 EGP", event.message.body)
        assertEquals("vendor_orders", event.message.channelId)
        assertEquals(mapOf("type" to "NEW_ORDER", "orderId" to "1042", "status" to "PLACED"), event.message.data)
    }

    @Test
    fun `the customer hears when it's accepted, with the time in Cairo`() {
        notifier.accepted(order(OrderStatus.PREPARING))

        val event = events.single()
        assertEquals(1L, event.userId)
        assertEquals("It's being prepared · arrives around 8:40 PM", event.message.body)
        assertEquals("order_updates", event.message.channelId)
    }

    @Test
    fun `a rejected paid order says why and that the money is back`() {
        notifier.rejected(order(OrderStatus.REJECTED, PaymentStatus.REFUNDED).apply { reasonCode = "TOO_BUSY" })

        assertEquals("The kitchen is too busy right now. Your payment has been refunded.", events.single().message.body)
    }

    @Test
    fun `on the way, delivered and a vendor cancel reach the customer, ready doesn't`() {
        notifier.statusChanged(order(OrderStatus.READY))
        notifier.statusChanged(order(OrderStatus.OUT_FOR_DELIVERY))
        notifier.statusChanged(order(OrderStatus.DELIVERED))
        notifier.statusChanged(order(OrderStatus.CANCELLED).apply { cancelledBy = OrderActor.VENDOR; reasonCode = "OTHER"; reasonNote = "Gas cut" })

        assertEquals(
            listOf("ORDER_OUT_FOR_DELIVERY", "ORDER_DELIVERED", "ORDER_CANCELLED"),
            events.map { it.message.data["type"] }
        )
        assertEquals("Gas cut", events.last().message.body)
    }

    @Test
    fun `a new time is sent with the new arrival time`() {
        notifier.etaChanged(order(OrderStatus.PREPARING).apply { promisedAt = Instant.parse("2026-12-18T18:55:00Z") })

        assertEquals("Now arriving around 8:55 PM", events.single().message.body)
    }

    @Test
    fun `an expired order mentions nothing about refunds when it was cash`() {
        notifier.expired(order(OrderStatus.EXPIRED))

        assertEquals("The kitchen didn't answer in time.", events.single().message.body)
    }
}
