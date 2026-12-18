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

data class OrderStatusTimingEvent(val orderId: Long, val fulfillmentType: String, val status: String, val changedAt: Instant)
data class OrderTimingTrendDto(
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val preparationOrderCount: Long,
    val averagePreparationMinutes: Double?,
    val deliveryOrderCount: Long,
    val averageDeliveryMinutes: Double?
)
data class OrderTimingAnalyticsResponse(
    val period: AnalyticsPeriodDto,
    val averagePreparationMinutes: Double?,
    val medianPreparationMinutes: Double?,
    val averageDeliveryMinutes: Double?,
    val medianDeliveryMinutes: Double?,
    val trend: List<OrderTimingTrendDto>
)

@Repository
class OrderTimingAnalyticsRepository(private val jdbc: JdbcTemplate) {
    fun findStatusEvents(vendorId: Long, start: Timestamp, endExclusive: Timestamp): List<OrderStatusTimingEvent> =
        jdbc.query(
            """
            SELECT history.order_id, orders.fulfillment_type, history.to_status, history.changed_at
            FROM order_status_history history
            INNER JOIN orders ON orders.id = history.order_id
            WHERE orders.vendor_id = ?
              AND history.to_status IN ('PREPARING', 'READY', 'OUT_FOR_DELIVERY', 'DELIVERED')
              AND history.changed_at < ?
              AND history.order_id IN (
                  SELECT completed.order_id
                  FROM order_status_history completed
                  WHERE completed.to_status IN ('READY', 'DELIVERED')
                    AND completed.changed_at >= ? AND completed.changed_at < ?
              )
            ORDER BY history.order_id, history.changed_at, history.id
            """.trimIndent(),
            { rs, _ ->
                OrderStatusTimingEvent(
                    rs.getLong("order_id"), rs.getString("fulfillment_type"),
                    rs.getString("to_status"), rs.getTimestamp("changed_at").toInstant()
                )
            },
            vendorId, endExclusive, start, endExclusive
        )
}

@Service
class OrderTimingAnalyticsService(private val repository: OrderTimingAnalyticsRepository) {
    @Transactional(readOnly = true)
    fun get(vendorId: Long, periodDays: Int): OrderTimingAnalyticsResponse {
        val period = AnalyticsPeriods.resolve(periodDays)
        val startInstant = period.startDate.atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant()
        val endExclusiveInstant = period.endDate.plusDays(1).atStartOfDay(AnalyticsPeriods.BUSINESS_ZONE).toInstant()
        val events = repository.findStatusEvents(vendorId, Timestamp.from(startInstant), Timestamp.from(endExclusiveInstant))
        val stages = events.groupBy(OrderStatusTimingEvent::orderId).mapNotNull { (_, orderEvents) ->
            val statuses = orderEvents.groupBy(OrderStatusTimingEvent::status)
            val prepStart = statuses["PREPARING"]?.minOfOrNull(OrderStatusTimingEvent::changedAt)
            val prepEnd = statuses["READY"]?.minOfOrNull(OrderStatusTimingEvent::changedAt)
            val deliveryStart = statuses["OUT_FOR_DELIVERY"]?.minOfOrNull(OrderStatusTimingEvent::changedAt)
            val delivered = statuses["DELIVERED"]?.minOfOrNull(OrderStatusTimingEvent::changedAt)
            val deliveryOrder = orderEvents.first().fulfillmentType == "DELIVERY"
            val preparation = validMinutes(prepStart, prepEnd)
                ?.takeIf { inPeriod(prepEnd!!, period.startDate, period.endDate) }
            val delivery = if (deliveryOrder) validMinutes(deliveryStart, delivered)
                ?.takeIf { inPeriod(delivered!!, period.startDate, period.endDate) } else null
            if (preparation == null && delivery == null) null
            else TimingStages(preparation?.let { TimedDuration(prepEnd!!, it) }, delivery?.let { TimedDuration(delivered!!, it) })
        }

        val weekly = period.days == 30
        val firstBucket = if (weekly) period.startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else period.startDate
        val bucketStarts = generateSequence(firstBucket) { it.plusDays(if (weekly) 7 else 1) }
            .takeWhile { it <= period.endDate }.toList()
        val format = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
        val trends = bucketStarts.map { start ->
            val end = minOf(period.endDate, if (weekly) start.plusDays(6) else start)
            val prep = stages.mapNotNull { it.preparation?.takeIf { timed -> timed.completedAt.toLocalDate() in start..end } }
            val delivery = stages.mapNotNull { it.delivery?.takeIf { timed -> timed.completedAt.toLocalDate() in start..end } }
            OrderTimingTrendDto(
                if (start == end) start.format(format) else "${start.format(format)}–${end.format(format)}",
                start, end, prep.size.toLong(), prep.map(TimedDuration::minutes).averageOrNull(),
                delivery.size.toLong(), delivery.map(TimedDuration::minutes).averageOrNull()
            )
        }
        val preparationValues = stages.mapNotNull { it.preparation?.minutes }
        val deliveryValues = stages.mapNotNull { it.delivery?.minutes }
        return OrderTimingAnalyticsResponse(
            AnalyticsPeriodDto(period.days, period.startDate, period.endDate),
            preparationValues.averageOrNull(), preparationValues.medianOrNull(),
            deliveryValues.averageOrNull(), deliveryValues.medianOrNull(), trends
        )
    }

    private fun validMinutes(start: Instant?, end: Instant?): Double? {
        if (start == null || end == null || end <= start) return null
        return java.time.Duration.between(start, end).toMillis() / 60_000.0
    }

    private fun inPeriod(instant: Instant, start: LocalDate, end: LocalDate): Boolean {
        val date = instant.atZone(AnalyticsPeriods.BUSINESS_ZONE).toLocalDate()
        return date in start..end
    }

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()
    private fun List<Double>.medianOrNull(): Double? {
        if (isEmpty()) return null
        val sorted = sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle] else (sorted[middle - 1] + sorted[middle]) / 2.0
    }

    private fun Instant.toLocalDate(): LocalDate = atZone(AnalyticsPeriods.BUSINESS_ZONE).toLocalDate()
    private data class TimedDuration(val completedAt: Instant, val minutes: Double)
    private data class TimingStages(val preparation: TimedDuration?, val delivery: TimedDuration?)
}

@RestController
@RequestMapping("/api/vendor/analytics")
@PreAuthorize("hasRole('VENDOR')")
class OrderTimingAnalyticsController(private val service: OrderTimingAnalyticsService) {
    @GetMapping("/order-preparation-delivery-time")
    fun get(
        @RequestParam(defaultValue = "7") periodDays: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): OrderTimingAnalyticsResponse {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return service.get(vendorId, periodDays)
    }
}
