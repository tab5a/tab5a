package com.tab5a.backend.analytics.dto

import java.time.LocalDate
import java.math.BigDecimal
import com.tab5a.backend.checkout.model.FulfillmentType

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

data class DishSalesRankingDto(
    val menuItemId: Long,
    val dishName: String,
    val quantitySold: Long,
    val revenue: BigDecimal
)

data class DishSalesRankingResponse(
    val period: AnalyticsPeriodDto,
    val bestSellers: List<DishSalesRankingDto>,
    val worstSellers: List<DishSalesRankingDto>
)

data class FulfillmentRevenueDto(
    val fulfillmentType: FulfillmentType,
    val orderCount: Long,
    val revenue: BigDecimal
)

data class FulfillmentRevenueResponse(
    val period: AnalyticsPeriodDto,
    val methods: List<FulfillmentRevenueDto>
)

data class AverageOrderValueBucketDto(
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val orderCount: Long,
    val averageOrderValue: BigDecimal?
)

data class AverageOrderValueTrendResponse(
    val period: AnalyticsPeriodDto,
    val aggregation: String,
    val buckets: List<AverageOrderValueBucketDto>
)
