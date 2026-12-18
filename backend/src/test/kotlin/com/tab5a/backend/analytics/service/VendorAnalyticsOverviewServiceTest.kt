package com.tab5a.backend.analytics.service

import com.tab5a.backend.analytics.dto.AnalyticsComparisonPeriod
import com.tab5a.backend.analytics.repository.DeliveredDishProfitAggregate
import com.tab5a.backend.analytics.repository.DeliveredRevenueSummary
import com.tab5a.backend.analytics.repository.DishCoOccurrenceAggregate
import com.tab5a.backend.analytics.repository.VendorAnalyticsOverviewRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class VendorAnalyticsOverviewServiceTest {

    private val now = Instant.parse("2026-12-18T12:00:00Z")
    private lateinit var repo: VendorAnalyticsOverviewRepository
    private lateinit var service: VendorAnalyticsOverviewService

    @BeforeEach
    fun setUp() {
        repo = mockk()
        service = VendorAnalyticsOverviewService(repo, Clock.fixed(now, ZoneOffset.UTC))
    }

    @Test
    fun `rejects invalid period parameter`() {
        val ex = assertThrows<ResponseStatusException> {
            service.getOverview(10L, "WEEKLY")
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `returns null profit and margin instead of fabricating when no COGS data exists`() {
        every { repo.findDeliveredRevenueSummary(10L, any(), any()) } returnsMany listOf(
            DeliveredRevenueSummary(5L, BigDecimal("1000.00")),
            DeliveredRevenueSummary(0L, BigDecimal.ZERO)
        )
        every { repo.findDeliveredDishProfitAggregates(10L, any(), any()) } returnsMany listOf(
            listOf(
                DeliveredDishProfitAggregate(1L, "Tagine", 5L, 5L, BigDecimal("1000.00"), BigDecimal.ZERO, BigDecimal.ZERO)
            ),
            emptyList()
        )
        every { repo.findDeliveredOrderSubtotals(10L, any(), any()) } returns emptyList()
        every { repo.countMultiItemDeliveredOrders(10L, any(), any()) } returns 1L

        val result = service.getOverview(10L, "MOM")

        assertEquals(AnalyticsComparisonPeriod.MOM, result.period)
        assertEquals(BigDecimal("1000.00"), result.totalRevenue)
        assertNull(result.totalRevenueDeltaPercent) // zero baseline
        assertFalse(result.hasCostData)
        assertNull(result.netProfit)
        assertNull(result.avgProfitMarginPercent)
        assertNull(result.lowProfitAlert)
        assertEquals(6, result.growthSeries.size)
        assertTrue(result.frequentlyOrderedTogether.isEmpty())
    }

    @Test
    fun `computes profit, deltas, partial coverage, low profit alert, and co-occurrence`() {
        every { repo.findDeliveredRevenueSummary(10L, any(), any()) } returnsMany listOf(
            DeliveredRevenueSummary(10L, BigDecimal("2000.00")),
            DeliveredRevenueSummary(8L, BigDecimal("1000.00"))
        )
        every { repo.findDeliveredDishProfitAggregates(10L, any(), any()) } returnsMany listOf(
            listOf(
                DeliveredDishProfitAggregate(
                    menuItemId = 1L, dishName = "Vine Leaves", quantitySold = 20L, orderCount = 10L,
                    revenue = BigDecimal("1000.00"), revenueWithCost = BigDecimal("1000.00"), totalCost = BigDecimal("750.00")
                ),
                DeliveredDishProfitAggregate(
                    menuItemId = 2L, dishName = "Bread", quantitySold = 10L, orderCount = 8L,
                    revenue = BigDecimal("1000.00"), revenueWithCost = BigDecimal.ZERO, totalCost = BigDecimal.ZERO
                )
            ),
            listOf(
                DeliveredDishProfitAggregate(
                    menuItemId = 1L, dishName = "Vine Leaves", quantitySold = 10L, orderCount = 5L,
                    revenue = BigDecimal("500.00"), revenueWithCost = BigDecimal("500.00"), totalCost = BigDecimal("300.00")
                )
            )
        )
        every { repo.findDeliveredOrderSubtotals(10L, any(), any()) } returns emptyList()
        every { repo.countMultiItemDeliveredOrders(10L, any(), any()) } returns 4L
        every { repo.findFrequentlyOrderedTogether(10L, any(), any(), 5) } returns listOf(
            DishCoOccurrenceAggregate(1L, "Vine Leaves", 2L, "Bread", 3L)
        )

        val result = service.getOverview(10L, "yoy")

        assertEquals(AnalyticsComparisonPeriod.YOY, result.period)
        assertEquals(12, result.growthSeries.size)
        assertEquals(100.0, result.totalRevenueDeltaPercent)
        assertTrue(result.hasCostData)
        assertEquals(50.0, result.costCoveragePercent)
        assertEquals(BigDecimal("250.00"), result.netProfit)
        assertEquals(25.0, result.avgProfitMarginPercent)
        assertEquals(25.0, result.netProfitDeltaPercent) // (250 - 200) / 200 * 100
        assertEquals(-15.0, result.avgProfitMarginDeltaPoints) // 25% - 40%
        assertNotNull(result.lowProfitAlert)
        assertEquals("Vine Leaves", result.lowProfitAlert!!.dishName)
        assertEquals(75.0, result.lowProfitAlert!!.cogsPercent)
        assertEquals(75.0, result.frequentlyOrderedTogether.single().coOccurrencePercent)
    }
}
