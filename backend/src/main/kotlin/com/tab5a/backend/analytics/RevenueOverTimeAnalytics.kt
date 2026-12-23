package com.tab5a.backend.analytics

import com.tab5a.backend.analytics.dto.AnalyticsPeriodDto
import com.tab5a.backend.analytics.service.AnalyticsPeriods
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.stereotype.Repository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.math.RoundingMode
import java.sql.Timestamp
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class RevenueOrderRecord(val createdAt: Instant, val total: BigDecimal)
data class RevenueBucketDto(
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val orderCount: Long,
    val revenue: BigDecimal
)
data class RevenueOverTimeResponse(
    val period: AnalyticsPeriodDto,
    val granularity: String,
    val totalRevenue: BigDecimal,
    val orderCount: Long,
    val buckets: List<RevenueBucketDto>
)

enum class RevenueGranularity { DAILY, WEEKLY, MONTHLY }

@Repository
class RevenueOverTimeRepository(private val jdbc: JdbcTemplate) {
    fun findCompletedOrders(vendorId: Long, start: Timestamp, endExclusive: Timestamp): List<RevenueOrderRecord> =
        jdbc.query(
            """
            SELECT created_at, total
            FROM orders
            WHERE vendor_id = ? AND status = 'DELIVERED'
              AND created_at >= ? AND created_at < ?
            ORDER BY created_at ASC, id ASC
            """.trimIndent(),
            { rs, _ -> RevenueOrderRecord(rs.getTimestamp("created_at").toInstant(), rs.getBigDecimal("total")) },
            vendorId, start, endExclusive
        )
}

@Service
class RevenueOverTimeService(private val repository: RevenueOverTimeRepository) {
    @Transactional(readOnly = true)
    fun get(vendorId: Long, periodDays: Int, granularityValue: String): RevenueOverTimeResponse {
        val granularity = try { RevenueGranularity.valueOf(granularityValue.uppercase(Locale.ROOT)) }
        catch (_: IllegalArgumentException) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "granularity must be DAILY, WEEKLY or MONTHLY")
        }
        val period = AnalyticsPeriods.resolve(periodDays)
        val start = Timestamp.from(period.startDate.atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val endExclusive = Timestamp.from(period.endDate.plusDays(1).atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val records = repository.findCompletedOrders(vendorId, start, endExclusive)
        val bucketStarts = when (granularity) {
            RevenueGranularity.DAILY -> generateSequence(period.startDate) { it.plusDays(1) }.takeWhile { it <= period.endDate }.toList()
            RevenueGranularity.WEEKLY -> generateSequence(period.startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
                .takeWhile { it <= period.endDate }.toList()
            RevenueGranularity.MONTHLY -> generateSequence(period.startDate.withDayOfMonth(1)) { it.plusMonths(1) }
                .takeWhile { it <= period.endDate }.toList()
        }
        val formatter = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
        val grouped = records.groupBy { record ->
            val date = record.createdAt.atZone(AnalyticsPeriods.BUSINESS_ZONE).toLocalDate()
            when (granularity) {
                RevenueGranularity.DAILY -> date
                RevenueGranularity.WEEKLY -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                RevenueGranularity.MONTHLY -> date.withDayOfMonth(1)
            }
        }
        val buckets = bucketStarts.map { bucketStart ->
            val naturalEnd = when (granularity) {
                RevenueGranularity.DAILY -> bucketStart
                RevenueGranularity.WEEKLY -> bucketStart.plusDays(6)
                RevenueGranularity.MONTHLY -> bucketStart.with(TemporalAdjusters.lastDayOfMonth())
            }
            val visibleStart = maxOf(period.startDate, bucketStart)
            val visibleEnd = minOf(period.endDate, naturalEnd)
            val orders = grouped[bucketStart].orEmpty()
            val revenue = orders.fold(BigDecimal.ZERO) { sum, order -> sum + order.total }
            RevenueBucketDto(
                label = if (visibleStart == visibleEnd) visibleStart.format(formatter)
                    else "${visibleStart.format(formatter)}–${visibleEnd.format(formatter)}",
                startDate = visibleStart,
                endDate = visibleEnd,
                orderCount = orders.size.toLong(),
                revenue = revenue.setScale(2, RoundingMode.HALF_UP)
            )
        }
        val total = records.fold(BigDecimal.ZERO) { sum, order -> sum + order.total }.setScale(2, RoundingMode.HALF_UP)
        return RevenueOverTimeResponse(
            AnalyticsPeriodDto(period.days, period.startDate, period.endDate), granularity.name,
            total, records.size.toLong(), buckets
        )
    }
}

@RestController
@RequestMapping("/api/vendor/analytics")
@PreAuthorize("hasRole('VENDOR')")
class RevenueOverTimeController(private val service: RevenueOverTimeService) {
    @GetMapping("/revenue-over-time")
    fun get(
        @RequestParam(defaultValue = "30") periodDays: Int,
        @RequestParam(defaultValue = "DAILY") granularity: String,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): RevenueOverTimeResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return service.get(vendorId, periodDays, granularity)
    }
}
