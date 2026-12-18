package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.VendorSalesAggregate
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class VendorEarningsServiceTest {

    private val orderRepository: OrderRepository = mockk()
    private val service = VendorEarningsService(orderRepository)

    @Test
    fun `getSummary computes total sales average order and Cairo month boundary`() {
        val first = Instant.parse("2026-10-15T10:00:00Z")
        val last = Instant.parse("2026-12-10T10:00:00Z")
        val agg = object : VendorSalesAggregate {
            override val totalSales = BigDecimal("1000.00")
            override val completedOrders = 3L
            override val firstOrderAt = first
            override val lastOrderAt = last
        }
        val fromSlot = slot<Instant>()
        every { orderRepository.aggregateVendorSales(5L, VendorEarningsService.COUNTED_STATUSES) } returns agg
        every {
            orderRepository.sumVendorSalesSince(5L, VendorEarningsService.COUNTED_STATUSES, capture(fromSlot))
        } returns BigDecimal("420.5")

        // 2026-12-01T00:00:00+02:00 (Africa/Cairo) == 2026-11-30T22:00:00Z
        val clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC)
        val summary = service.getSummary(5L, clock)

        assertEquals(Instant.parse("2026-11-30T22:00:00Z"), fromSlot.captured)
        assertEquals("EGP", summary.currency)
        assertEquals(BigDecimal("1000.00"), summary.totalSales)
        assertEquals(BigDecimal("420.50"), summary.thisMonthSales)
        assertEquals(3L, summary.completedOrders)
        assertEquals(BigDecimal("333.33"), summary.averageOrderValue)
        assertEquals(first, summary.firstOrderAt)
        assertEquals(last, summary.lastOrderAt)
    }

    @Test
    fun `getSummary handles zero orders safely`() {
        val emptyAgg = object : VendorSalesAggregate {
            override val totalSales: BigDecimal? = null
            override val completedOrders = 0L
            override val firstOrderAt: Instant? = null
            override val lastOrderAt: Instant? = null
        }
        every { orderRepository.aggregateVendorSales(5L, VendorEarningsService.COUNTED_STATUSES) } returns emptyAgg
        every { orderRepository.sumVendorSalesSince(5L, VendorEarningsService.COUNTED_STATUSES, any()) } returns null

        val summary = service.getSummary(5L)
        assertEquals(BigDecimal("0.00"), summary.totalSales)
        assertEquals(BigDecimal("0.00"), summary.thisMonthSales)
        assertEquals(0L, summary.completedOrders)
        assertEquals(BigDecimal("0.00"), summary.averageOrderValue)
        assertNull(summary.firstOrderAt)
    }

    @Test
    fun `earnings count every order the kitchen got, except stopped ones`() {
        assertEquals(
            setOf(OrderStatus.PLACED, OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY, OrderStatus.DELIVERED),
            VendorEarningsService.COUNTED_STATUSES
        )
    }
}
