package com.tab5a.backend.analytics.service

import com.tab5a.backend.analytics.dto.AnalyticsComparisonPeriod
import com.tab5a.backend.analytics.dto.DishProfitComparisonDto
import com.tab5a.backend.analytics.dto.GrowthSeriesPointDto
import com.tab5a.backend.analytics.dto.LowProfitAlertDto
import com.tab5a.backend.analytics.dto.OrderedTogetherPairDto
import com.tab5a.backend.analytics.dto.TopSellingDishDto
import com.tab5a.backend.analytics.dto.VendorAnalyticsOverviewResponse
import com.tab5a.backend.analytics.repository.DeliveredDishProfitAggregate
import com.tab5a.backend.analytics.repository.VendorAnalyticsOverviewRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.math.RoundingMode
import java.sql.Timestamp
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Service
class VendorAnalyticsOverviewService(
    private val overviewRepository: VendorAnalyticsOverviewRepository,
    private val clock: Clock = Clock.systemUTC()
) {
    @Transactional(readOnly = true)
    fun getOverview(vendorId: Long, periodParam: String): VendorAnalyticsOverviewResponse {
        val period = when (periodParam.trim().uppercase(Locale.ROOT)) {
            "MOM" -> AnalyticsComparisonPeriod.MOM
            "YOY" -> AnalyticsComparisonPeriod.YOY
            else -> throw ResponseStatusException(HttpStatus.BAD_REQUEST, "period must be MOM or YOY")
        }

        val zone = AnalyticsPeriods.BUSINESS_ZONE
        val today = LocalDate.now(clock.withZone(zone))
        val currentMonth = YearMonth.from(today)

        val currentStartDate: LocalDate
        val currentEndExclusiveDate: LocalDate
        val prevStartDate: LocalDate
        val prevEndExclusiveDate: LocalDate
        val seriesMonthCount: Int

        if (period == AnalyticsComparisonPeriod.MOM) {
            currentStartDate = currentMonth.atDay(1)
            currentEndExclusiveDate = today.plusDays(1)
            prevStartDate = currentMonth.minusMonths(1).atDay(1)
            prevEndExclusiveDate = currentMonth.atDay(1)
            seriesMonthCount = 6
        } else {
            currentStartDate = currentMonth.minusMonths(11).atDay(1)
            currentEndExclusiveDate = today.plusDays(1)
            prevStartDate = currentStartDate.minusYears(1)
            prevEndExclusiveDate = currentEndExclusiveDate.minusYears(1)
            seriesMonthCount = 12
        }

        val curStartTs = Timestamp.from(currentStartDate.atStartOfDay(zone).toInstant())
        val curEndTs = Timestamp.from(currentEndExclusiveDate.atStartOfDay(zone).toInstant())
        val prevStartTs = Timestamp.from(prevStartDate.atStartOfDay(zone).toInstant())
        val prevEndTs = Timestamp.from(prevEndExclusiveDate.atStartOfDay(zone).toInstant())

        val currentSummary = overviewRepository.findDeliveredRevenueSummary(vendorId, curStartTs, curEndTs)
        val prevSummary = overviewRepository.findDeliveredRevenueSummary(vendorId, prevStartTs, prevEndTs)

        val currentDishes = overviewRepository.findDeliveredDishProfitAggregates(vendorId, curStartTs, curEndTs)
        val prevDishes = overviewRepository.findDeliveredDishProfitAggregates(vendorId, prevStartTs, prevEndTs)

        val currentProfit = computeProfitTotals(currentDishes)
        val prevProfit = computeProfitTotals(prevDishes)

        val totalRevenue = currentSummary.totalSubtotal.setScale(2, RoundingMode.HALF_UP)
        val prevRevenue = prevSummary.totalSubtotal.setScale(2, RoundingMode.HALF_UP)

        val topDish = currentDishes.firstOrNull { it.quantitySold > 0 }?.let {
            TopSellingDishDto(
                menuItemId = it.menuItemId,
                dishName = it.dishName,
                quantitySold = it.quantitySold,
                orderCount = it.orderCount
            )
        }

        val dishComparison = currentDishes.take(TOP_COMPARISON_LIMIT).map { dish ->
            val hasCost = dish.revenueWithCost > BigDecimal.ZERO
            val profit = if (hasCost) dish.revenueWithCost.subtract(dish.totalCost).setScale(2, RoundingMode.HALF_UP) else null
            val cogsPct = if (hasCost) round1(dish.totalCost.multiply(HUNDRED).divide(dish.revenueWithCost, 4, RoundingMode.HALF_UP)) else null
            DishProfitComparisonDto(
                menuItemId = dish.menuItemId,
                dishName = dish.dishName,
                quantitySold = dish.quantitySold,
                revenue = dish.revenue.setScale(2, RoundingMode.HALF_UP),
                netProfit = profit,
                cogsPercent = cogsPct,
                hasCostData = hasCost
            )
        }

        val lowProfitAlert = computeLowProfitAlert(currentDishes)

        val seriesMonths = (seriesMonthCount - 1 downTo 0).map { currentMonth.minusMonths(it.toLong()) }
        val earliestNeededMonth = seriesMonths.first().minusYears(1)
        val seriesStartTs = Timestamp.from(earliestNeededMonth.atDay(1).atStartOfDay(zone).toInstant())
        val seriesRecords = overviewRepository.findDeliveredOrderSubtotals(vendorId, seriesStartTs, curEndTs)
        val revenueByMonth = seriesRecords.groupBy { YearMonth.from(it.createdAt.atZone(zone)) }
            .mapValues { (_, list) ->
                list.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.subtotal) }.setScale(2, RoundingMode.HALF_UP)
            }
        val growthSeries = seriesMonths.map { ym ->
            GrowthSeriesPointDto(
                label = ym.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                year = ym.year,
                month = ym.monthValue,
                currentRevenue = revenueByMonth[ym] ?: BigDecimal.ZERO.setScale(2),
                previousYearRevenue = revenueByMonth[ym.minusYears(1)] ?: BigDecimal.ZERO.setScale(2)
            )
        }

        val multiItemCount = overviewRepository.countMultiItemDeliveredOrders(vendorId, curStartTs, curEndTs)
        val pairs = if (multiItemCount >= MIN_MULTI_ITEM_ORDERS) {
            overviewRepository.findFrequentlyOrderedTogether(vendorId, curStartTs, curEndTs, TOP_PAIRS_LIMIT)
                .map { pair ->
                    val pct = round1(
                        BigDecimal(pair.pairOrderCount)
                            .multiply(HUNDRED)
                            .divide(BigDecimal(multiItemCount), 4, RoundingMode.HALF_UP)
                    )
                    OrderedTogetherPairDto(
                        firstMenuItemId = pair.firstMenuItemId,
                        firstDishName = pair.firstDishName,
                        secondMenuItemId = pair.secondMenuItemId,
                        secondDishName = pair.secondDishName,
                        pairOrderCount = pair.pairOrderCount,
                        coOccurrencePercent = pct
                    )
                }
        } else {
            emptyList()
        }

        return VendorAnalyticsOverviewResponse(
            period = period,
            startDate = currentStartDate,
            endDate = today,
            totalRevenue = totalRevenue,
            totalRevenueDeltaPercent = percentDelta(totalRevenue, prevRevenue),
            deliveredOrderCount = currentSummary.orderCount,
            netProfit = currentProfit.netProfit,
            netProfitDeltaPercent = if (currentProfit.netProfit != null && prevProfit.netProfit != null) {
                percentDelta(currentProfit.netProfit, prevProfit.netProfit)
            } else null,
            avgProfitMarginPercent = currentProfit.marginPercent,
            avgProfitMarginDeltaPoints = if (currentProfit.marginPercent != null && prevProfit.marginPercent != null) {
                round1(BigDecimal.valueOf(currentProfit.marginPercent - prevProfit.marginPercent))
            } else null,
            hasCostData = currentProfit.hasCostData,
            costCoveragePercent = currentProfit.costCoveragePercent,
            topSellingDish = topDish,
            lowProfitAlert = lowProfitAlert,
            dishProfitComparison = dishComparison,
            growthSeries = growthSeries,
            frequentlyOrderedTogether = pairs,
            multiItemOrderCount = multiItemCount
        )
    }

    private data class ProfitTotals(
        val hasCostData: Boolean,
        val costCoveragePercent: Double,
        val netProfit: BigDecimal?,
        val marginPercent: Double?
    )

    private fun computeProfitTotals(dishes: List<DeliveredDishProfitAggregate>): ProfitTotals {
        val totalItemRevenue = dishes.fold(BigDecimal.ZERO) { acc, d -> acc.add(d.revenue) }
        val revenueWithCost = dishes.fold(BigDecimal.ZERO) { acc, d -> acc.add(d.revenueWithCost) }
        val totalCost = dishes.fold(BigDecimal.ZERO) { acc, d -> acc.add(d.totalCost) }

        if (revenueWithCost <= BigDecimal.ZERO) {
            return ProfitTotals(hasCostData = false, costCoveragePercent = 0.0, netProfit = null, marginPercent = null)
        }
        val profit = revenueWithCost.subtract(totalCost).setScale(2, RoundingMode.HALF_UP)
        val margin = round1(profit.multiply(HUNDRED).divide(revenueWithCost, 4, RoundingMode.HALF_UP))
        val coverage = if (totalItemRevenue > BigDecimal.ZERO) {
            round1(revenueWithCost.multiply(HUNDRED).divide(totalItemRevenue, 4, RoundingMode.HALF_UP))
        } else 0.0
        return ProfitTotals(
            hasCostData = true,
            costCoveragePercent = coverage.coerceIn(0.0, 100.0),
            netProfit = profit,
            marginPercent = margin
        )
    }

    private fun computeLowProfitAlert(dishes: List<DeliveredDishProfitAggregate>): LowProfitAlertDto? {
        val soldDishes = dishes.filter { it.quantitySold > 0 }
        if (soldDishes.isEmpty()) return null
        val avgQty = soldDishes.map { it.quantitySold }.average()
        val topThreeIds = soldDishes.take(3).map { it.menuItemId }.toSet()

        return soldDishes
            .filter { it.revenueWithCost > BigDecimal.ZERO && (it.quantitySold >= avgQty || it.menuItemId in topThreeIds) }
            .map { dish ->
                val cogsPct = round1(dish.totalCost.multiply(HUNDRED).divide(dish.revenueWithCost, 4, RoundingMode.HALF_UP))
                val marginPct = round1(BigDecimal.valueOf(100.0 - cogsPct))
                LowProfitAlertDto(
                    menuItemId = dish.menuItemId,
                    dishName = dish.dishName,
                    quantitySold = dish.quantitySold,
                    cogsPercent = cogsPct,
                    marginPercent = marginPct
                )
            }
            .filter { it.cogsPercent >= HIGH_COGS_THRESHOLD_PERCENT }
            .maxWithOrNull(compareBy<LowProfitAlertDto> { it.cogsPercent }.thenBy { it.quantitySold })
    }

    private fun percentDelta(current: BigDecimal, previous: BigDecimal): Double? {
        if (previous.compareTo(BigDecimal.ZERO) == 0) return null
        val delta = current.subtract(previous)
            .multiply(HUNDRED)
            .divide(previous.abs(), 4, RoundingMode.HALF_UP)
        return round1(delta)
    }

    private fun round1(value: BigDecimal): Double = value.setScale(1, RoundingMode.HALF_UP).toDouble()

    companion object {
        private val HUNDRED = BigDecimal("100")
        private const val TOP_COMPARISON_LIMIT = 4
        private const val TOP_PAIRS_LIMIT = 5
        private const val MIN_MULTI_ITEM_ORDERS = 2L
        const val HIGH_COGS_THRESHOLD_PERCENT = 65.0
    }
}
