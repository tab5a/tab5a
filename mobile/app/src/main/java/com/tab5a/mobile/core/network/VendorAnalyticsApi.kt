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
    val revenue: Double,
    val netProfit: Double? = null,
    val cogsPercent: Double? = null,
    val hasCostData: Boolean = false
)

data class GrowthSeriesPointDto(
    val label: String,
    val year: Int,
    val month: Int,
    val currentRevenue: Double,
    val previousYearRevenue: Double
)

data class OrderedTogetherPairDto(
    val firstMenuItemId: Long,
    val firstDishName: String,
    val secondMenuItemId: Long,
    val secondDishName: String,
    val pairOrderCount: Long,
    val coOccurrencePercent: Double
)

data class VendorAnalyticsOverviewResponseDto(
    val period: String = "MOM",
    val startDate: String = "",
    val endDate: String = "",
    val currency: String = "EGP",
    val totalRevenue: Double = 0.0,
    val totalRevenueDeltaPercent: Double? = null,
    val deliveredOrderCount: Long = 0,
    val netProfit: Double? = null,
    val netProfitDeltaPercent: Double? = null,
    val avgProfitMarginPercent: Double? = null,
    val avgProfitMarginDeltaPoints: Double? = null,
    val hasCostData: Boolean = false,
    val costCoveragePercent: Double = 0.0,
    val topSellingDish: TopSellingDishDto? = null,
    val lowProfitAlert: LowProfitAlertDto? = null,
    val dishProfitComparison: List<DishProfitComparisonDto> = emptyList(),
    val growthSeries: List<GrowthSeriesPointDto> = emptyList(),
    val frequentlyOrderedTogether: List<OrderedTogetherPairDto> = emptyList(),
    val multiItemOrderCount: Long = 0
)

interface VendorAnalyticsApi {
    @GET("/api/vendor/analytics/overview")
    suspend fun getOverview(
        @Query("period") period: String = "MOM"
    ): VendorAnalyticsOverviewResponseDto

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
