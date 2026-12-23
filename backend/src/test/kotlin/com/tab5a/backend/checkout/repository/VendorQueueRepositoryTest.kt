package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.service.VendorOrderService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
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

    private fun order(
        vendorId: Long,
        status: OrderStatus,
        sentToKitchenAt: Instant? = null,
        vendorNotifiedAt: Instant? = null,
        createdAt: Instant = now,
        userId: Long = 1L,
        placedAt: Instant? = null
    ) = orderRepository.save(
        Order(
            userId = userId, vendorId = vendorId, status = status, placedAt = placedAt,
            subtotal = BigDecimal("100.00"), deliveryFee = BigDecimal("25.00"), total = BigDecimal("125.00"),
            paymentMethodId = "cod", phone = "+201065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 45,
            sentToKitchenAt = sentToKitchenAt, acceptDeadline = sentToKitchenAt?.plusSeconds(300),
            vendorNotifiedAt = vendorNotifiedAt, createdAt = createdAt
        )
    )

    @Test
    fun `every unfinished checkout of the user comes back, newest first`() {
        val older = order(20L, OrderStatus.PENDING, createdAt = now.minusSeconds(120))
        val newest = order(20L, OrderStatus.PENDING, createdAt = now)
        order(20L, OrderStatus.PLACED, createdAt = now.plusSeconds(10))
        order(20L, OrderStatus.PENDING, userId = 2L)

        val pending = orderRepository.findByUserIdAndStatusForUpdate(1L, OrderStatus.PENDING)

        assertEquals(listOf(newest.id, older.id), pending.map { it.id })
    }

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

    // ORD-03 (TAB-317): what the order timer job picks up

    @Test
    fun `release picks placed orders past their grace period that the vendor hasn't heard of`() {
        val due = order(20L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(5))
        order(20L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(5), vendorNotifiedAt = now.minusSeconds(1))
        order(20L, OrderStatus.PLACED, sentToKitchenAt = now.plusSeconds(60))
        order(20L, OrderStatus.PREPARING, sentToKitchenAt = now.minusSeconds(60))

        assertEquals(listOf(due.id), orderRepository.findIdsToRelease(now))
    }

    @Test
    fun `expire picks placed orders whose accept deadline has passed`() {
        val due = order(20L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(300))
        order(20L, OrderStatus.PLACED, sentToKitchenAt = now.minusSeconds(299))
        order(20L, OrderStatus.PREPARING, sentToKitchenAt = now.minusSeconds(900))

        assertEquals(listOf(due.id), orderRepository.findIdsToExpire(now))
    }

    @Test
    fun `cleanup picks checkouts still pending past the cutoff`() {
        val stale = order(20L, OrderStatus.PENDING, createdAt = now.minusSeconds(901))
        order(20L, OrderStatus.PENDING, createdAt = now.minusSeconds(600))
        order(20L, OrderStatus.CANCELLED, createdAt = now.minusSeconds(3600))

        assertEquals(listOf(stale.id), orderRepository.findIdsOfUnfinishedCheckouts(now.minusSeconds(900)))
    }

    @Test
    fun `the vendor's lock only finds their own order`() {
        val mine = order(20L, OrderStatus.PLACED, sentToKitchenAt = now)

        assertNotNull(orderRepository.findByIdAndVendorIdForUpdate(mine.id, 20L))
        assertNull(orderRepository.findByIdAndVendorIdForUpdate(mine.id, 21L))
    }

    // ORD-05 (TAB-322): the customer's Orders tab

    @Test
    fun `my orders are the ones I placed, still-moving first, then newest first`() {
        val oldDelivered = order(20L, OrderStatus.DELIVERED, placedAt = now.minusSeconds(7200))
        val newDelivered = order(20L, OrderStatus.DELIVERED, placedAt = now.minusSeconds(3600))
        val preparing = order(21L, OrderStatus.PREPARING, placedAt = now.minusSeconds(9000))
        val placed = order(20L, OrderStatus.PLACED, placedAt = now.minusSeconds(60))
        order(20L, OrderStatus.PENDING) // unfinished checkout
        order(20L, OrderStatus.CANCELLED) // abandoned checkout, never placed
        order(20L, OrderStatus.DELIVERED, placedAt = now, userId = 2L) // someone else's

        val first = orderRepository.findPlacedByUser(1L, com.tab5a.backend.checkout.service.CustomerOrderService.ACTIVE,
            org.springframework.data.domain.PageRequest.of(0, 3))
        val second = orderRepository.findPlacedByUser(1L, com.tab5a.backend.checkout.service.CustomerOrderService.ACTIVE,
            org.springframework.data.domain.PageRequest.of(1, 3))

        assertEquals(listOf(placed.id, preparing.id, newDelivered.id), first.content.map { it.id })
        assertTrue(first.hasNext())
        assertEquals(listOf(oldDelivered.id), second.content.map { it.id })
    }
}
