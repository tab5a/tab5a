package com.tab5a.backend.analytics

import com.tab5a.backend.analytics.service.AnalyticsPeriods
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalTime

class NewReturningCustomersServiceTest {
    @Test
    fun `classifies active customers using the shared vendor order history aggregation`() {
        val period = AnalyticsPeriods.resolve(7)
        val zone = AnalyticsPeriods.BUSINESS_ZONE
        fun at(dayOffset: Long) = period.startDate.plusDays(dayOffset).atTime(LocalTime.NOON).atZone(zone).toInstant()
        val repository = mockk<CustomerAnalyticsRepository>()
        every { repository.findQualifyingOrders(91L, any(), any()) } returns listOf(
            CustomerOrderEvent(1L, at(1), 2L, at(-12)),
            CustomerOrderEvent(2L, at(2), 1L, at(2))
        )
        val service = NewReturningCustomersService(CustomerAnalyticsService(repository))

        val response = service.get(91L, 7)

        assertEquals(1L, response.newCustomers)
        assertEquals(1L, response.returningCustomers)
        assertEquals(2L, response.totalCustomers)
    }
}
