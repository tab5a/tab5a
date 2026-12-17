package com.tab5a.mobile.core.network

import retrofit2.http.GET
import retrofit2.http.Query

data class AnalyticsPeriodDto(
    val periodDays: Int,
    val startDate: String,
    val endDate: String
)

data class DishSelloutDurationDto(
    val menuItemId: Long,
    val dishName: String,
    val soldOutBatches: Int,
    val averageDurationSeconds: Double?
)

data class SelloutDurationAnalyticsResponseDto(
    val period: AnalyticsPeriodDto,
    val dishes: List<DishSelloutDurationDto> = emptyList()
)

interface VendorAnalyticsApi {
    @GET("/api/vendor/analytics/sellout-duration")
    suspend fun getSelloutDurations(
        @Query("periodDays") periodDays: Int
    ): SelloutDurationAnalyticsResponseDto
}
