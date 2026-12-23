package com.tab5a.backend.analytics.controller

import com.tab5a.backend.analytics.dto.SelloutDurationAnalyticsResponse
import com.tab5a.backend.analytics.dto.CancellationAnalyticsResponse
import com.tab5a.backend.analytics.dto.DishSalesRankingResponse
import com.tab5a.backend.analytics.dto.FulfillmentRevenueResponse
import com.tab5a.backend.analytics.dto.AverageOrderValueTrendResponse
import com.tab5a.backend.analytics.dto.VendorAnalyticsOverviewResponse
import com.tab5a.backend.analytics.service.VendorAnalyticsOverviewService
import com.tab5a.backend.analytics.service.VendorAnalyticsService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/vendor/analytics")
@PreAuthorize("hasRole('VENDOR')")
class VendorAnalyticsController(
    private val vendorAnalyticsService: VendorAnalyticsService,
    private val vendorAnalyticsOverviewService: VendorAnalyticsOverviewService
) {
    @GetMapping("/overview")
    fun getOverview(
        @RequestParam(defaultValue = "MOM") period: String,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): VendorAnalyticsOverviewResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return vendorAnalyticsOverviewService.getOverview(vendorId, period)
    }
    @GetMapping("/sellout-duration")
    fun getSelloutDurations(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): SelloutDurationAnalyticsResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return vendorAnalyticsService.getSelloutDurations(vendorId, periodDays)
    }

    @GetMapping("/cancellations")
    fun getCancellationAnalytics(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): CancellationAnalyticsResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return vendorAnalyticsService.getCancellationAnalytics(vendorId, periodDays)
    }

    @GetMapping("/best-worst-selling")
    fun getDishSalesRanking(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): DishSalesRankingResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return vendorAnalyticsService.getDishSalesRanking(vendorId, periodDays)
    }

    @GetMapping("/fulfillment-revenue")
    fun getFulfillmentRevenue(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): FulfillmentRevenueResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return vendorAnalyticsService.getFulfillmentRevenue(vendorId, periodDays)
    }

    @GetMapping("/average-order-value")
    fun getAverageOrderValueTrend(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): AverageOrderValueTrendResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return vendorAnalyticsService.getAverageOrderValueTrend(vendorId, periodDays)
    }
}
