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
import java.sql.Timestamp
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class CustomerOrderEvent(
    val customerId: Long,
    val createdAt: Instant,
    val qualifyingOrderNumber: Long,
    val firstQualifyingOrderAt: Instant
)
data class CustomerRateTrendDto(
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val repeatCustomers: Long,
    val totalCustomers: Long,
    val repeatRatePercent: Double
)
data class RepeatCustomerRateResponse(
    val period: AnalyticsPeriodDto,
    val repeatCustomerCount: Long,
    val totalCustomerCount: Long,
    val repeatRatePercent: Double,
    val trend: List<CustomerRateTrendDto>
)
@Repository
class CustomerAnalyticsRepository(private val jdbc: JdbcTemplate) {
    /** Period orders with each customer's qualifying-order position in their vendor-scoped history. */
    fun findQualifyingOrders(vendorId: Long, start: Timestamp, endExclusive: Timestamp): List<CustomerOrderEvent> =
        jdbc.query(
            """
            WITH qualifying_orders AS (
                SELECT user_id, created_at,
                       COUNT(*) OVER (
                           PARTITION BY user_id ORDER BY created_at, id
                           ROWS BETWEEN UNBOUNDED PRECEDING AND CURRENT ROW
                       ) AS qualifying_order_number,
                       MIN(created_at) OVER (PARTITION BY user_id) AS first_qualifying_order_at
                FROM orders
                WHERE vendor_id = ? AND status = 'DELIVERED' AND created_at < ?
            )
            SELECT user_id, created_at, qualifying_order_number, first_qualifying_order_at
            FROM qualifying_orders
            WHERE created_at >= ?
            ORDER BY user_id ASC, created_at ASC
            """.trimIndent(),
            { rs, _ ->
                CustomerOrderEvent(
                    rs.getLong("user_id"), rs.getTimestamp("created_at").toInstant(),
                    rs.getLong("qualifying_order_number"), rs.getTimestamp("first_qualifying_order_at").toInstant()
                )
            },
            vendorId, endExclusive, start
        )
}

/** Shared customer/order definitions used by both repeat-rate and new-vs-returning analytics. */
@Service
class CustomerAnalyticsService(private val repository: CustomerAnalyticsRepository) {
    @Transactional(readOnly = true)
    fun repeatRate(vendorId: Long, periodDays: Int): RepeatCustomerRateResponse {
        val aggregation = aggregate(vendorId, periodDays)
        val active = aggregation.eventsByCustomer
        val repeat = active.values.count { events -> events.any { it.qualifyingOrderNumber >= 2L } }
        val trend = aggregation.bucketRanges.map { (start, end) ->
            val activeIds = aggregation.eventsByCustomer.mapValues { (_, events) ->
                events.filter { it.localDate() in start..end }
            }.filterValues { it.isNotEmpty() }
            val repeatIds = activeIds.values.count { events ->
                events.any { it.qualifyingOrderNumber >= 2L }
            }
            val total = activeIds.size
            CustomerRateTrendDto(
                aggregation.label(start, end), start, end, repeatIds.toLong(), total.toLong(),
                if (total == 0) 0.0 else repeatIds * 100.0 / total
            )
        }
        return RepeatCustomerRateResponse(
            aggregation.periodDto,
            repeat.toLong(), active.size.toLong(),
            if (active.isEmpty()) 0.0 else repeat * 100.0 / active.size,
            trend
        )
    }

    internal fun aggregate(vendorId: Long, periodDays: Int): CustomerAggregation {
        val period = AnalyticsPeriods.resolve(periodDays)
        val start = Timestamp.from(period.startDate.atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val endExclusive = Timestamp.from(period.endDate.plusDays(1).atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant())
        val events = repository.findQualifyingOrders(vendorId, start, endExclusive)
        val grouped = events.groupBy(CustomerOrderEvent::customerId).mapValues { (_, list) -> list.sortedBy(CustomerOrderEvent::createdAt) }
        val weekly = period.days == 30
        val first = if (weekly) period.startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else period.startDate
        val starts = generateSequence(first) { it.plusDays(if (weekly) 7 else 1) }.takeWhile { it <= period.endDate }.toList()
        val ranges = starts.map { bucketStart ->
            maxOf(period.startDate, bucketStart) to minOf(period.endDate, if (weekly) bucketStart.plusDays(6) else bucketStart)
        }
        return CustomerAggregation(
            AnalyticsPeriodDto(period.days, period.startDate, period.endDate), period.startDate,
            start.toInstant(), grouped, ranges
        )
    }

    private fun CustomerOrderEvent.localDate(): LocalDate = createdAt.atZone(AnalyticsPeriods.BUSINESS_ZONE).toLocalDate()

    internal data class CustomerAggregation(
        val periodDto: AnalyticsPeriodDto,
        val startDate: LocalDate,
        val startInstant: Instant,
        val eventsByCustomer: Map<Long, List<CustomerOrderEvent>>,
        val bucketRanges: List<Pair<LocalDate, LocalDate>>
    ) {
        fun label(start: LocalDate, end: LocalDate): String {
            val format = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
            val startText = start.format(format)
            return if (start == end) startText else "$startText–${end.format(format)}"
        }
    }
}

@RestController
@RequestMapping("/api/vendor/analytics")
@PreAuthorize("hasRole('VENDOR')")
class CustomerAnalyticsController(private val service: CustomerAnalyticsService) {
    @GetMapping("/repeat-customer-rate")
    fun repeatRate(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): RepeatCustomerRateResponse = service.repeatRate(vendorId(currentUser), periodDays)

    private fun vendorId(user: AuthenticatedUser?): Long = user?.userId
        ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}
