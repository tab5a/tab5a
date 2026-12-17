package com.tab5a.backend.analytics.service

import com.tab5a.backend.analytics.dto.AnalyticsPeriodDto
import com.tab5a.backend.analytics.dto.CancellationAnalyticsResponse
import com.tab5a.backend.analytics.dto.CancellationReasonCountDto
import com.tab5a.backend.analytics.dto.DishSalesRankingDto
import com.tab5a.backend.analytics.dto.DishSalesRankingResponse
import com.tab5a.backend.analytics.dto.FulfillmentRevenueDto
import com.tab5a.backend.analytics.dto.FulfillmentRevenueResponse
import com.tab5a.backend.analytics.dto.AverageOrderValueBucketDto
import com.tab5a.backend.analytics.dto.AverageOrderValueTrendResponse
import com.tab5a.backend.analytics.dto.DishSelloutDurationDto
import com.tab5a.backend.analytics.dto.SelloutDurationAnalyticsResponse
import com.tab5a.backend.analytics.repository.VendorAnalyticsRepository
import com.tab5a.backend.checkout.model.FulfillmentType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    @Transactional(readOnly = true)
    fun getCancellationAnalytics(vendorId: Long, periodDays: Int): CancellationAnalyticsResponse {
        val period = AnalyticsPeriods.resolve(periodDays)
        val start = Timestamp.from(period.startDate.atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val endExclusive = Timestamp.from(
            period.endDate.plusDays(1).atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant()
        )
        val summary = vendorAnalyticsRepository.findCancellationSummary(vendorId, start, endExclusive)
        val reasons = vendorAnalyticsRepository.findCancellationReasons(vendorId, start, endExclusive)
            .map {
                CancellationReasonCountDto(
                    reason = it.reason,
                    cancelledOrders = it.cancelledOrders,
                    percentOfCancellations = if (summary.cancelledOrders == 0L) 0.0
                    else it.cancelledOrders * 100.0 / summary.cancelledOrders
                )
            }
        return CancellationAnalyticsResponse(
            period = AnalyticsPeriodDto(period.days, period.startDate, period.endDate),
            totalOrders = summary.totalOrders,
            cancelledOrders = summary.cancelledOrders,
            cancellationRatePercent = if (summary.totalOrders == 0L) 0.0
            else summary.cancelledOrders * 100.0 / summary.totalOrders,
            reasons = reasons
        )
    }

    @Transactional(readOnly = true)
    fun getDishSalesRanking(vendorId: Long, periodDays: Int): DishSalesRankingResponse {
        val period = AnalyticsPeriods.resolve(periodDays)
        val start = Timestamp.from(period.startDate.atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val endExclusive = Timestamp.from(
            period.endDate.plusDays(1).atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant()
        )
        val sales = vendorAnalyticsRepository.findDishSales(vendorId, start, endExclusive)
        val ranking = sales.map {
            DishSalesRankingDto(it.menuItemId, it.dishName, it.quantitySold, it.revenue)
        }
        return DishSalesRankingResponse(
            period = AnalyticsPeriodDto(period.days, period.startDate, period.endDate),
            bestSellers = ranking.take(5),
            worstSellers = ranking.sortedWith(
                compareBy<DishSalesRankingDto> { it.quantitySold }
                    .thenBy { it.revenue }
                    .thenBy { it.dishName.lowercase() }
                    .thenBy { it.menuItemId }
            ).take(5)
        )
    }

    @Transactional(readOnly = true)
    fun getFulfillmentRevenue(vendorId: Long, periodDays: Int): FulfillmentRevenueResponse {
        val period = AnalyticsPeriods.resolve(periodDays)
        val start = Timestamp.from(period.startDate.atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val endExclusive = Timestamp.from(
            period.endDate.plusDays(1).atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant()
        )
        val aggregates = vendorAnalyticsRepository.findFulfillmentRevenue(vendorId, start, endExclusive)
            .associateBy { it.fulfillmentType }
        val methods = FulfillmentType.entries.map { type ->
            val aggregate = aggregates[type]
            FulfillmentRevenueDto(
                fulfillmentType = type,
                orderCount = aggregate?.orderCount ?: 0,
                revenue = aggregate?.revenue ?: java.math.BigDecimal.ZERO
            )
        }
        return FulfillmentRevenueResponse(
            period = AnalyticsPeriodDto(period.days, period.startDate, period.endDate),
            methods = methods
        )
    }

    @Transactional(readOnly = true)
    fun getAverageOrderValueTrend(vendorId: Long, periodDays: Int): AverageOrderValueTrendResponse {
        val period = AnalyticsPeriods.resolve(periodDays)
        val start = Timestamp.from(period.startDate.atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val endExclusive = Timestamp.from(
            period.endDate.plusDays(1).atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant()
        )
        val records = vendorAnalyticsRepository.findCompletedOrderValues(vendorId, start, endExclusive)
        val weekly = period.days == 30
        val valuesByBucket = records.groupBy { record ->
            val localDate = record.createdAt.atZone(AnalyticsPeriods.BUSINESS_ZONE).toLocalDate()
            if (weekly) localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else localDate
        }
        val firstBucket = if (weekly) period.startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        else period.startDate
        val bucketStarts = generateSequence(firstBucket) { it.plusDays(if (weekly) 7 else 1) }
            .takeWhile { it <= period.endDate }
            .toList()
        val dateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
        val buckets = bucketStarts.map { bucketStart ->
            val bucketEnd = if (weekly) bucketStart.plusDays(6) else bucketStart
            val visibleStart = maxOf(bucketStart, period.startDate)
            val visibleEnd = minOf(bucketEnd, period.endDate)
            val recordsInBucket = valuesByBucket[bucketStart].orEmpty()
            val count = recordsInBucket.size.toLong()
            val total = recordsInBucket.fold(BigDecimal.ZERO) { sum, record -> sum.add(record.total) }
            AverageOrderValueBucketDto(
                label = if (weekly) "${visibleStart.format(dateFormatter)}–${visibleEnd.format(dateFormatter)}"
                    else visibleStart.format(dateFormatter),
                startDate = visibleStart,
                endDate = visibleEnd,
                orderCount = count,
                averageOrderValue = if (count == 0L) null else total.divide(BigDecimal(count), 2, RoundingMode.HALF_UP)
            )
        }
        return AverageOrderValueTrendResponse(
            period = AnalyticsPeriodDto(period.days, period.startDate, period.endDate),
            aggregation = if (weekly) "WEEKLY" else "DAILY",
            buckets = buckets
        )
    }
}
