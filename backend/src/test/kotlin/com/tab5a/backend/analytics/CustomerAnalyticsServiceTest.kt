package com.tab5a.backend.analytics

import com.tab5a.backend.analytics.service.AnalyticsPeriods
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalTime

class CustomerAnalyticsServiceTest {
    private val repository = mockk<CustomerAnalyticsRepository>()
    private val service = CustomerAnalyticsService(repository)

    @Test
    fun `repeat rate and new versus returning share delivered customer history`() {
        val period = AnalyticsPeriods.resolve(7)
        val zone = AnalyticsPeriods.BUSINESS_ZONE
        fun at(dayOffset: Long) = period.startDate.plusDays(dayOffset).atTime(LocalTime.NOON).atZone(zone).toInstant()
        every { repository.findQualifyingOrders(91L, any(), any()) } returns listOf(
            CustomerOrderEvent(1L, at(1), 2L, at(-12)), // returning and repeat
            CustomerOrderEvent(2L, at(2), 1L, at(2)) // new
        )

        val repeat = service.repeatRate(91L, 7)

        assertEquals(1L, repeat.repeatCustomerCount)
        assertEquals(2L, repeat.totalCustomerCount)
        assertEquals(50.0, repeat.repeatRatePercent, 0.001)
        assertEquals(7, repeat.trend.size)
        verify(exactly = 1) { repository.findQualifyingOrders(91L, any(), any()) }
    }

    @Test
    fun `repeat rate safely handles a period without customers`() {
        every { repository.findQualifyingOrders(5L, any(), any()) } returns emptyList()

        val response = service.repeatRate(5L, 30)

        assertEquals(0L, response.repeatCustomerCount)
        assertEquals(0L, response.totalCustomerCount)
        assertEquals(0.0, response.repeatRatePercent, 0.001)
        assertTrue(response.trend.isNotEmpty())
        assertEquals(0.0, response.trend.first().repeatRatePercent, 0.001)
    }
}
