package com.tab5a.backend.analytics

import com.tab5a.backend.analytics.dto.AnalyticsPeriodDto
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

data class NewReturningCustomersResponse(
    val period: AnalyticsPeriodDto,
    val newCustomers: Long,
    val returningCustomers: Long,
    val totalCustomers: Long
)

@Service
class NewReturningCustomersService(private val customerAnalyticsService: CustomerAnalyticsService) {
    @Transactional(readOnly = true)
    fun get(vendorId: Long, periodDays: Int): NewReturningCustomersResponse {
        val aggregation = customerAnalyticsService.aggregate(vendorId, periodDays)
        val activeCustomers = aggregation.eventsByCustomer.values
        val newCustomers = activeCustomers.count { events ->
            events.first().firstQualifyingOrderAt >= aggregation.startInstant
        }
        return NewReturningCustomersResponse(
            aggregation.periodDto,
            newCustomers.toLong(),
            (activeCustomers.size - newCustomers).toLong(),
            activeCustomers.size.toLong()
        )
    }
}

@RestController
@RequestMapping("/api/vendor/analytics")
@PreAuthorize("hasRole('VENDOR')")
class NewReturningCustomersController(private val service: NewReturningCustomersService) {
    @GetMapping("/new-vs-returning-customers")
    fun get(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): NewReturningCustomersResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return service.get(vendorId, periodDays)
    }
}
