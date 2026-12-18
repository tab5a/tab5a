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

data class CancellationReasonCountDto(
    val reason: String,
    val cancelledOrders: Long,
    val percentOfCancellations: Double
)

data class CancellationAnalyticsResponseDto(
    val period: AnalyticsPeriodDto,
    val totalOrders: Long,
    val cancelledOrders: Long,
    val cancellationRatePercent: Double,
    val reasons: List<CancellationReasonCountDto> = emptyList()
)

data class CustomerRateTrendDto(
    val label: String,
    val startDate: String,
    val endDate: String,
    val repeatCustomers: Long,
    val totalCustomers: Long,
    val repeatRatePercent: Double
)

data class RepeatCustomerRateResponseDto(
    val period: AnalyticsPeriodDto,
    val repeatCustomerCount: Long,
    val totalCustomerCount: Long,
    val repeatRatePercent: Double,
    val trend: List<CustomerRateTrendDto> = emptyList()
)

data class DishSalesRankingDto(
    val menuItemId: Long,
    val dishName: String,
    val quantitySold: Long,
    val revenue: Double
)

data class DishSalesRankingResponseDto(
    val period: AnalyticsPeriodDto,
    val bestSellers: List<DishSalesRankingDto> = emptyList(),
    val worstSellers: List<DishSalesRankingDto> = emptyList()
)

data class NewReturningCustomersResponseDto(
    val period: AnalyticsPeriodDto,
    val newCustomers: Long,
    val returningCustomers: Long,
    val totalCustomers: Long
)

data class FulfillmentRevenueDto(
    val fulfillmentType: String,
    val orderCount: Long,
    val revenue: Double
)

data class FulfillmentRevenueResponseDto(
    val period: AnalyticsPeriodDto,
    val methods: List<FulfillmentRevenueDto> = emptyList()
)

data class OrderTimingTrendDto(
    val label: String,
    val startDate: String,
    val endDate: String,
    val preparationOrderCount: Long,
    val averagePreparationMinutes: Double?,
    val deliveryOrderCount: Long,
    val averageDeliveryMinutes: Double?
)

data class OrderTimingAnalyticsResponseDto(
    val period: AnalyticsPeriodDto,
    val averagePreparationMinutes: Double?,
    val medianPreparationMinutes: Double?,
    val averageDeliveryMinutes: Double?,
    val medianDeliveryMinutes: Double?,
    val trend: List<OrderTimingTrendDto> = emptyList()
)

data class AverageOrderValueBucketDto(
    val label: String,
    val startDate: String,
    val endDate: String,
    val orderCount: Long,
    val averageOrderValue: Double?
)

data class AverageOrderValueTrendResponseDto(
    val period: AnalyticsPeriodDto,
    val aggregation: String,
    val buckets: List<AverageOrderValueBucketDto> = emptyList()
)

data class RevenueBucketDto(
    val label: String,
    val startDate: String,
    val endDate: String,
    val orderCount: Long,
    val revenue: Double
)

data class RevenueOverTimeResponseDto(
    val period: AnalyticsPeriodDto,
    val granularity: String,
    val totalRevenue: Double,
    val orderCount: Long,
    val buckets: List<RevenueBucketDto> = emptyList()
)

interface VendorAnalyticsApi {
    @GET("/api/vendor/analytics/sellout-duration")
    suspend fun getSelloutDurations(
        @Query("periodDays") periodDays: Int
    ): SelloutDurationAnalyticsResponseDto

    @GET("/api/vendor/analytics/cancellations")
    suspend fun getCancellationAnalytics(
        @Query("periodDays") periodDays: Int
    ): CancellationAnalyticsResponseDto

    @GET("/api/vendor/analytics/repeat-customer-rate")
    suspend fun getRepeatCustomerRate(
        @Query("periodDays") periodDays: Int
    ): RepeatCustomerRateResponseDto

    @GET("/api/vendor/analytics/best-worst-selling")
    suspend fun getDishSalesRanking(
        @Query("periodDays") periodDays: Int
    ): DishSalesRankingResponseDto

    @GET("/api/vendor/analytics/new-vs-returning-customers")
    suspend fun getNewVsReturningCustomers(
        @Query("periodDays") periodDays: Int
    ): NewReturningCustomersResponseDto

    @GET("/api/vendor/analytics/fulfillment-revenue")
    suspend fun getFulfillmentRevenue(
        @Query("periodDays") periodDays: Int
    ): FulfillmentRevenueResponseDto

    @GET("/api/vendor/analytics/order-preparation-delivery-time")
    suspend fun getOrderTimingAnalytics(
        @Query("periodDays") periodDays: Int
    ): OrderTimingAnalyticsResponseDto

    @GET("/api/vendor/analytics/average-order-value")
    suspend fun getAverageOrderValueTrend(
        @Query("periodDays") periodDays: Int
    ): AverageOrderValueTrendResponseDto

    @GET("/api/vendor/analytics/revenue-over-time")
    suspend fun getRevenueOverTime(
        @Query("periodDays") periodDays: Int,
        @Query("granularity") granularity: String
    ): RevenueOverTimeResponseDto
}
