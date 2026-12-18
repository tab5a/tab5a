package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.dto.VendorEarningsSummaryResponse
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.ZoneId

@Service
class VendorEarningsService(
    private val orderRepository: OrderRepository
) {

    companion object {
        // Every order placed with the kitchen that wasn't stopped (rejected, expired, cancelled, refused).
        // Same orders as before TAB-304, when these were PAID / CONFIRMED / DELIVERED.
        val COUNTED_STATUSES: Set<OrderStatus> = setOf(
            OrderStatus.PLACED,
            OrderStatus.PREPARING,
            OrderStatus.READY,
            OrderStatus.OUT_FOR_DELIVERY,
            OrderStatus.DELIVERED
        )
        val CAIRO_ZONE: ZoneId = ZoneId.of("Africa/Cairo")
        private val ZERO_MONEY: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    }

    @Transactional(readOnly = true)
    fun getSummary(vendorId: Long, clock: Clock = Clock.systemUTC()): VendorEarningsSummaryResponse {
        val aggregate = orderRepository.aggregateVendorSales(vendorId, COUNTED_STATUSES)
        val startOfMonth = clock.instant()
            .atZone(CAIRO_ZONE)
            .withDayOfMonth(1)
            .toLocalDate()
            .atStartOfDay(CAIRO_ZONE)
            .toInstant()

        val totalSales = (aggregate.totalSales ?: BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
        val thisMonthSales = (orderRepository.sumVendorSalesSince(vendorId, COUNTED_STATUSES, startOfMonth) ?: BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)
        val completedOrders = aggregate.completedOrders
        val averageOrderValue = if (completedOrders > 0L) {
            totalSales.divide(BigDecimal.valueOf(completedOrders), 2, RoundingMode.HALF_UP)
        } else {
            ZERO_MONEY
        }

        return VendorEarningsSummaryResponse(
            currency = "EGP",
            totalSales = totalSales,
            thisMonthSales = thisMonthSales,
            completedOrders = completedOrders,
            averageOrderValue = averageOrderValue,
            firstOrderAt = aggregate.firstOrderAt,
            lastOrderAt = aggregate.lastOrderAt
        )
    }
}
