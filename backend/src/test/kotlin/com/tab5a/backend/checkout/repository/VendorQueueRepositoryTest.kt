package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.service.VendorOrderService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import java.math.BigDecimal
import java.time.Instant

// ORD-02 (TAB-313): the live queue query against a real database
@DataJpaTest(
    properties = [
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
    ]
)
class VendorQueueRepositoryTest {

    @Autowired
    private lateinit var orderRepository: OrderRepository

    private val now = Instant.parse("2026-12-18T10:00:00Z")

    private fun order(vendorId: Long, status: OrderStatus, sentToKitchenAt: Instant? = null) = orderRepository.save(
        Order(
            userId = 1L, vendorId = vendorId, status = status,
            subtotal = BigDecimal("100.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("125.00"),
            paymentMethodId = "cod", phone = "+201065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 45,
            sentToKitchenAt = sentToKitchenAt
        )
    )

    @Test
    fun `the queue has released new orders and orders in progress, for this kitchen only`() {
        val released = order(20L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(60))
        val justReleased = order(20L, OrderStatus.PLACED, sentToKitchenAt = now)
        order(20L, OrderStatus.PLACED, sentToKitchenAt = now.plusSeconds(60)) // still in the customer's 2 minutes
        order(20L, OrderStatus.PENDING) // checkout not finished (e.g. online payment not done)
        val preparing = order(20L, OrderStatus.PREPARING, sentToKitchenAt = now.minusSeconds(600))
        val ready = order(20L, OrderStatus.READY, sentToKitchenAt = now.minusSeconds(900))
        val onTheWay = order(20L, OrderStatus.OUT_FOR_DELIVERY, sentToKitchenAt = now.minusSeconds(1200))
        listOf(OrderStatus.DELIVERED, OrderStatus.REJECTED, OrderStatus.EXPIRED, OrderStatus.CANCELLED, OrderStatus.REFUSED)
            .forEach { order(20L, it, sentToKitchenAt = now.minusSeconds(3600)) }
        order(21L, OrderStatus.PREPARING, sentToKitchenAt = now.minusSeconds(60)) // another kitchen

        val queue = orderRepository.findVendorQueue(20L, now, VendorOrderService.IN_PROGRESS)

        assertEquals(
            setOf(released.id, justReleased.id, preparing.id, ready.id, onTheWay.id),
            queue.map { it.id }.toSet()
        )
    }

    @Test
    fun `one order is found only for its own kitchen`() {
        val mine = order(20L, OrderStatus.DELIVERED)

        assertNotNull(orderRepository.findByIdAndVendorId(mine.id, 20L))
        assertNull(orderRepository.findByIdAndVendorId(mine.id, 21L))
    }
}
