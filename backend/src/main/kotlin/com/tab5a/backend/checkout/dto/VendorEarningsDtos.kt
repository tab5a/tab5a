package com.tab5a.backend.checkout.dto

import java.math.BigDecimal
import java.time.Instant

data class VendorEarningsSummaryResponse(
    val currency: String = "EGP",
    val totalSales: BigDecimal,
    val thisMonthSales: BigDecimal,
    val completedOrders: Long,
    val averageOrderValue: BigDecimal,
    val firstOrderAt: Instant?,
    val lastOrderAt: Instant?
)
