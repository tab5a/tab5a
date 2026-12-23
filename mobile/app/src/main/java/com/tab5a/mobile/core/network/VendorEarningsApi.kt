package com.tab5a.mobile.core.network

import retrofit2.http.GET

data class VendorEarningsSummaryDto(
    val currency: String = "EGP",
    val totalSales: Double = 0.0,
    val thisMonthSales: Double = 0.0,
    val completedOrders: Long = 0L,
    val averageOrderValue: Double = 0.0,
    val firstOrderAt: String? = null,
    val lastOrderAt: String? = null
)

interface VendorEarningsApi {
    @GET("/api/vendor/earnings/summary")
    suspend fun getSummary(): VendorEarningsSummaryDto
}
