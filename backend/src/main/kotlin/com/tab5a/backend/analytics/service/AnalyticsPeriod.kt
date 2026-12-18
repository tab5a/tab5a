package com.tab5a.backend.analytics.service

import com.tab5a.backend.discovery.service.KitchenAvailability
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.time.ZoneId

data class AnalyticsPeriod(
    val days: Int,
    val startDate: LocalDate,
    val endDate: LocalDate
)

object AnalyticsPeriods {
    val BUSINESS_ZONE: ZoneId = KitchenAvailability.ZONE

    fun resolve(days: Int): AnalyticsPeriod {
        if (days != 7 && days != 30) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "periodDays must be 7 or 30")
        }
        val today = LocalDate.now(BUSINESS_ZONE)
        return AnalyticsPeriod(days, today.minusDays(days.toLong() - 1), today)
    }
}
