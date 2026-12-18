package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.SelloutDurationAnalyticsResponseDto
import com.tab5a.mobile.core.network.VendorAnalyticsApi

class VendorAnalyticsRepository(
    private val vendorAnalyticsApi: VendorAnalyticsApi
) {
    suspend fun getSelloutDurations(periodDays: Int): SelloutDurationAnalyticsResponseDto =
        vendorAnalyticsApi.getSelloutDurations(periodDays)

    suspend fun getCancellationAnalytics(periodDays: Int) =
        vendorAnalyticsApi.getCancellationAnalytics(periodDays)

    suspend fun getRepeatCustomerRate(periodDays: Int) =
        vendorAnalyticsApi.getRepeatCustomerRate(periodDays)

    suspend fun getDishSalesRanking(periodDays: Int) =
        vendorAnalyticsApi.getDishSalesRanking(periodDays)

    suspend fun getNewVsReturningCustomers(periodDays: Int) =
        vendorAnalyticsApi.getNewVsReturningCustomers(periodDays)

    suspend fun getFulfillmentRevenue(periodDays: Int) =
        vendorAnalyticsApi.getFulfillmentRevenue(periodDays)

    suspend fun getOrderTimingAnalytics(periodDays: Int) =
        vendorAnalyticsApi.getOrderTimingAnalytics(periodDays)

    suspend fun getAverageOrderValueTrend(periodDays: Int) =
        vendorAnalyticsApi.getAverageOrderValueTrend(periodDays)

    suspend fun getRevenueOverTime(periodDays: Int, granularity: String) =
        vendorAnalyticsApi.getRevenueOverTime(periodDays, granularity)
}
