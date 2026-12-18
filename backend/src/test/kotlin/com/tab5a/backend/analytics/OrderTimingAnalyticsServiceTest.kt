package com.tab5a.backend.analytics

import com.tab5a.backend.analytics.service.AnalyticsPeriods
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalTime

class OrderTimingAnalyticsServiceTest {
    private val repository = mockk<OrderTimingAnalyticsRepository>()
    private val service = OrderTimingAnalyticsService(repository)

    @Test
    fun `prep and delivery durations use status history and exclude invalid and non delivery durations`() {
        val start = AnalyticsPeriods.resolve(7).startDate.atTime(LocalTime.NOON)
            .atZone(AnalyticsPeriods.BUSINESS_ZONE).toInstant()
        fun event(order: Long, fulfillment: String, status: String, minutes: Long) =
            OrderStatusTimingEvent(order, fulfillment, status, start.plusSeconds(minutes * 60))
        every { repository.findStatusEvents(22L, any(), any()) } returns listOf(
            event(1, "DELIVERY", "PREPARING", 0), event(1, "DELIVERY", "READY", 10),
            event(1, "DELIVERY", "OUT_FOR_DELIVERY", 12), event(1, "DELIVERY", "DELIVERED", 32),
            event(2, "PICKUP", "PREPARING", 40), event(2, "PICKUP", "READY", 70),
            event(2, "PICKUP", "OUT_FOR_DELIVERY", 71), event(2, "PICKUP", "DELIVERED", 90),
            event(3, "DELIVERY", "PREPARING", 100), // missing READY
            event(4, "DELIVERY", "PREPARING", 140), event(4, "DELIVERY", "READY", 130), // invalid prep
            event(4, "DELIVERY", "OUT_FOR_DELIVERY", 150), event(4, "DELIVERY", "DELIVERED", 165)
        )

        val response = service.get(22L, 7)

        assertEquals(20.0, response.averagePreparationMinutes!!, 0.001)
        assertEquals(20.0, response.medianPreparationMinutes!!, 0.001)
        assertEquals(17.5, response.averageDeliveryMinutes!!, 0.001)
        assertEquals(17.5, response.medianDeliveryMinutes!!, 0.001)
        assertEquals(2L, response.trend.sumOf { it.preparationOrderCount })
        assertEquals(2L, response.trend.sumOf { it.deliveryOrderCount })
    }
}
