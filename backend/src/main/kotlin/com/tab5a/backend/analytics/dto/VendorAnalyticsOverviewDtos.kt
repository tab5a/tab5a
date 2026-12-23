package com.tab5a.backend.analytics.dto

import java.math.BigDecimal
import java.time.LocalDate

enum class AnalyticsComparisonPeriod {
    MOM,
    YOY
}

data class TopSellingDishDto(
    val menuItemId: Long,
    val dishName: String,
    val quantitySold: Long,
    val orderCount: Long
)

data class LowProfitAlertDto(
    val menuItemId: Long,
    val dishName: String,
    val quantitySold: Long,
    val cogsPercent: Double,
    val marginPercent: Double
)

data class DishProfitComparisonDto(
    val menuItemId: Long,
    val dishName: String,
    val quantitySold: Long,
    val revenue: BigDecimal,
    val netProfit: BigDecimal?,
    val cogsPercent: Double?,
    val hasCostData: Boolean
)

data class GrowthSeriesPointDto(
    val label: String,
    val year: Int,
    val month: Int,
    val currentRevenue: BigDecimal,
    val previousYearRevenue: BigDecimal
)

data class OrderedTogetherPairDto(
    val firstMenuItemId: Long,
    val firstDishName: String,
    val secondMenuItemId: Long,
    val secondDishName: String,
    val pairOrderCount: Long,
    val coOccurrencePercent: Double
)

data class VendorAnalyticsOverviewResponse(
    val period: AnalyticsComparisonPeriod,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val currency: String = "EGP",
    val totalRevenue: BigDecimal,
    val totalRevenueDeltaPercent: Double?,
    val deliveredOrderCount: Long,
    val netProfit: BigDecimal?,
    val netProfitDeltaPercent: Double?,
    val avgProfitMarginPercent: Double?,
    val avgProfitMarginDeltaPoints: Double?,
    val hasCostData: Boolean,
    val costCoveragePercent: Double,
    val topSellingDish: TopSellingDishDto?,
    val lowProfitAlert: LowProfitAlertDto?,
    val dishProfitComparison: List<DishProfitComparisonDto>,
    val growthSeries: List<GrowthSeriesPointDto>,
    val frequentlyOrderedTogether: List<OrderedTogetherPairDto>,
    val multiItemOrderCount: Long
)
