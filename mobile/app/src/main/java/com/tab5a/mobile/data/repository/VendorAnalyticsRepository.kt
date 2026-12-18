package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.SelloutDurationAnalyticsResponseDto
import com.tab5a.mobile.core.network.VendorAnalyticsApi
import com.tab5a.mobile.core.network.VendorAnalyticsOverviewResponseDto

open class VendorAnalyticsRepository(
    private val vendorAnalyticsApi: VendorAnalyticsApi
) {
    open suspend fun getOverview(period: String): VendorAnalyticsOverviewResponseDto =
        vendorAnalyticsApi.getOverview(period)

    open suspend fun getSelloutDurations(periodDays: Int): SelloutDurationAnalyticsResponseDto =
        vendorAnalyticsApi.getSelloutDurations(periodDays)

    open suspend fun getCancellationAnalytics(periodDays: Int) =
        vendorAnalyticsApi.getCancellationAnalytics(periodDays)

    open suspend fun getRepeatCustomerRate(periodDays: Int) =
        vendorAnalyticsApi.getRepeatCustomerRate(periodDays)

    open suspend fun getDishSalesRanking(periodDays: Int) =
        vendorAnalyticsApi.getDishSalesRanking(periodDays)

    open suspend fun getNewVsReturningCustomers(periodDays: Int) =
        vendorAnalyticsApi.getNewVsReturningCustomers(periodDays)

    open suspend fun getFulfillmentRevenue(periodDays: Int) =
        vendorAnalyticsApi.getFulfillmentRevenue(periodDays)

    open suspend fun getOrderTimingAnalytics(periodDays: Int) =
        vendorAnalyticsApi.getOrderTimingAnalytics(periodDays)

    open suspend fun getAverageOrderValueTrend(periodDays: Int) =
        vendorAnalyticsApi.getAverageOrderValueTrend(periodDays)

    open suspend fun getRevenueOverTime(periodDays: Int, granularity: String) =
        vendorAnalyticsApi.getRevenueOverTime(periodDays, granularity)
}
