package com.tab5a.backend.analytics.dto

import java.time.LocalDate

data class AnalyticsPeriodDto(
    val periodDays: Int,
    val startDate: LocalDate,
    val endDate: LocalDate
)

data class DishSelloutDurationDto(
    val menuItemId: Long,
    val dishName: String,
    val soldOutBatches: Int,
    /** Null when this dish has no completed sell-out batches in the selected period. */
    val averageDurationSeconds: Double?
)

data class SelloutDurationAnalyticsResponse(
    val period: AnalyticsPeriodDto,
    val dishes: List<DishSelloutDurationDto>
)

data class CancellationReasonCountDto(
    val reason: String,
    val cancelledOrders: Long,
    val percentOfCancellations: Double
)

data class CancellationAnalyticsResponse(
    val period: AnalyticsPeriodDto,
    val totalOrders: Long,
    val cancelledOrders: Long,
    val cancellationRatePercent: Double,
    val reasons: List<CancellationReasonCountDto>
)
