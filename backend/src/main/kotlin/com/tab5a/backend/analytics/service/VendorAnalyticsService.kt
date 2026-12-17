package com.tab5a.backend.analytics.service

import com.tab5a.backend.analytics.dto.AnalyticsPeriodDto
import com.tab5a.backend.analytics.dto.DishSelloutDurationDto
import com.tab5a.backend.analytics.dto.SelloutDurationAnalyticsResponse
import com.tab5a.backend.analytics.repository.VendorAnalyticsRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class VendorAnalyticsService(
    private val vendorAnalyticsRepository: VendorAnalyticsRepository
) {
    @Transactional(readOnly = true)
    fun getSelloutDurations(vendorId: Long, periodDays: Int): SelloutDurationAnalyticsResponse {
        val period = AnalyticsPeriods.resolve(periodDays)
        val dishes = vendorAnalyticsRepository.findSelloutDurations(vendorId, period.startDate, period.endDate)
            .map {
                DishSelloutDurationDto(
                    menuItemId = it.menuItemId,
                    dishName = it.dishName,
                    soldOutBatches = it.soldOutBatches,
                    averageDurationSeconds = it.averageDurationSeconds
                )
            }
        return SelloutDurationAnalyticsResponse(
            period = AnalyticsPeriodDto(period.days, period.startDate, period.endDate),
            dishes = dishes
        )
    }
}
