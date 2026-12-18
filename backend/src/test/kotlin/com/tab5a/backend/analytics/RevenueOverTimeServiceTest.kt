package com.tab5a.backend.analytics

import com.tab5a.backend.analytics.service.AnalyticsPeriods
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalTime
import java.sql.Timestamp

class RevenueOverTimeServiceTest {
    private val repository = mockk<RevenueOverTimeRepository>()
    private val service = RevenueOverTimeService(repository)

    @Test
    fun `daily revenue sums completed vendor orders and fills empty dates`() {
        val period = AnalyticsPeriods.resolve(7)
        val zone = AnalyticsPeriods.BUSINESS_ZONE
        val first = period.startDate.atTime(LocalTime.NOON).atZone(zone).toInstant()
        val last = period.endDate.atTime(LocalTime.NOON).atZone(zone).toInstant()
        every { repository.findCompletedOrders(44L, any(), any()) } returns listOf(
            RevenueOrderRecord(first, BigDecimal("125.00")),
            RevenueOrderRecord(last, BigDecimal("75.00"))
        )

        val response = service.get(44L, 7, "daily")

        assertEquals(BigDecimal("200.00"), response.totalRevenue)
        assertEquals(2L, response.orderCount)
        assertEquals(7, response.buckets.size)
        assertEquals(1L, response.buckets.first().orderCount)
        assertEquals(BigDecimal("0.00"), response.buckets[1].revenue)
        verify(exactly = 1) { repository.findCompletedOrders(44L, any<Timestamp>(), any<Timestamp>()) }
    }

    @Test
    fun `monthly granularity groups date buckets and empty selection returns zeros`() {
        every { repository.findCompletedOrders(12L, any(), any()) } returns emptyList()

        val response = service.get(12L, 30, "MONTHLY")

        assertEquals("MONTHLY", response.granularity)
        assertEquals(BigDecimal("0.00"), response.totalRevenue)
        assertEquals(0L, response.orderCount)
        assertTrue(response.buckets.all { it.revenue.compareTo(BigDecimal.ZERO) == 0 })
    }
}
