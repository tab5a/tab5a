package com.tab5a.backend.analytics.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.LocalDate
import java.sql.Timestamp
import com.tab5a.backend.checkout.model.FulfillmentType

data class DishSelloutAggregate(
    val menuItemId: Long,
    val dishName: String,
    val soldOutBatches: Int,
    val averageDurationSeconds: Double?
)

data class CancellationSummaryAggregate(
    val totalOrders: Long,
    val cancelledOrders: Long
)

data class CancellationReasonAggregate(
    val reason: String,
    val cancelledOrders: Long
)

data class DishSalesAggregate(
    val menuItemId: Long,
    val dishName: String,
    val quantitySold: Long,
    val revenue: BigDecimal
)

data class FulfillmentRevenueAggregate(
    val fulfillmentType: FulfillmentType,
    val orderCount: Long,
    val revenue: BigDecimal
)

data class OrderValueRecord(
    val createdAt: java.time.Instant,
    val total: BigDecimal
)

@Repository
class VendorAnalyticsRepository(
    private val jdbcTemplate: JdbcTemplate
) {
    fun findSelloutDurations(vendorId: Long, startDate: LocalDate, endDate: LocalDate): List<DishSelloutAggregate> =
        jdbcTemplate.query(
            """
            SELECT menu_item.id AS menu_item_id,
                   menu_item.name AS dish_name,
                   COUNT(batch.id) AS sold_out_batches,
                   ROUND(AVG(TIMESTAMPDIFF(MICROSECOND, batch.batch_start_time, batch.sellout_time) / 1000000.0), 1)
                       AS average_duration_seconds
            FROM menu_items menu_item
            LEFT JOIN menu_item_daily_batches batch
              ON batch.menu_item_id = menu_item.id
             AND batch.business_date >= ?
             AND batch.business_date <= ?
             AND batch.batch_start_time IS NOT NULL
             AND batch.sellout_time IS NOT NULL
             AND batch.sellout_time >= batch.batch_start_time
            WHERE menu_item.vendor_id = ?
              AND menu_item.deleted_at IS NULL
            GROUP BY menu_item.id, menu_item.name
            ORDER BY menu_item.name ASC, menu_item.id ASC
            """.trimIndent(),
            { result, _ ->
                DishSelloutAggregate(
                    menuItemId = result.getLong("menu_item_id"),
                    dishName = result.getString("dish_name"),
                    soldOutBatches = result.getInt("sold_out_batches"),
                    averageDurationSeconds = result.getBigDecimal("average_duration_seconds")?.toDouble()
                )
            },
            startDate,
            endDate,
            vendorId
        )

    fun findCancellationSummary(vendorId: Long, start: Timestamp, endExclusive: Timestamp): CancellationSummaryAggregate =
        jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*) AS total_orders,
                   COALESCE(SUM(CASE WHEN status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_orders
            FROM orders
            WHERE vendor_id = ? AND created_at >= ? AND created_at < ?
            """.trimIndent(),
            { result, _ ->
                CancellationSummaryAggregate(
                    totalOrders = result.getLong("total_orders"),
                    cancelledOrders = result.getLong("cancelled_orders")
                )
            },
            vendorId,
            start,
            endExclusive
        )!!

    fun findCancellationReasons(vendorId: Long, start: Timestamp, endExclusive: Timestamp): List<CancellationReasonAggregate> =
        jdbcTemplate.query(
            """
            SELECT COALESCE(cancellation_reason, reason_code, 'UNSPECIFIED') AS reason,
                   COUNT(*) AS cancelled_orders
            FROM orders
            WHERE vendor_id = ?
              AND status = 'CANCELLED'
              AND created_at >= ? AND created_at < ?
            GROUP BY COALESCE(cancellation_reason, reason_code, 'UNSPECIFIED')
            ORDER BY cancelled_orders DESC, reason ASC
            """.trimIndent(),
            { result, _ ->
                CancellationReasonAggregate(
                    reason = result.getString("reason"),
                    cancelledOrders = result.getLong("cancelled_orders")
                )
            },
            vendorId,
            start,
            endExclusive
        )

    fun findDishSales(vendorId: Long, start: Timestamp, endExclusive: Timestamp): List<DishSalesAggregate> =
        jdbcTemplate.query(
            """
            SELECT menu_item.id AS menu_item_id,
                   menu_item.name AS dish_name,
                   COALESCE(sales.quantity_sold, 0) AS quantity_sold,
                   COALESCE(sales.revenue, 0.00) AS revenue
            FROM menu_items menu_item
            LEFT JOIN (
                SELECT order_item.menu_item_id,
                       SUM(order_item.quantity) AS quantity_sold,
                       SUM(order_item.total_price) AS revenue
                FROM order_items order_item
                INNER JOIN orders ON orders.id = order_item.order_id
                WHERE orders.vendor_id = ?
                  AND orders.created_at >= ? AND orders.created_at < ?
                  AND orders.status IN ('CONFIRMED', 'PAID', 'PLACED', 'PREPARING', 'READY', 'OUT_FOR_DELIVERY', 'DELIVERED')
                GROUP BY order_item.menu_item_id
            ) sales ON sales.menu_item_id = menu_item.id
            WHERE menu_item.vendor_id = ?
              AND menu_item.deleted_at IS NULL
            ORDER BY quantity_sold DESC, revenue DESC, dish_name ASC, menu_item_id ASC
            """.trimIndent(),
            { result, _ ->
                DishSalesAggregate(
                    menuItemId = result.getLong("menu_item_id"),
                    dishName = result.getString("dish_name"),
                    quantitySold = result.getLong("quantity_sold"),
                    revenue = result.getBigDecimal("revenue") ?: BigDecimal.ZERO
                )
            },
            vendorId,
            start,
            endExclusive,
            vendorId
        )

    fun findFulfillmentRevenue(vendorId: Long, start: Timestamp, endExclusive: Timestamp): List<FulfillmentRevenueAggregate> =
        jdbcTemplate.query(
            """
            SELECT fulfillment_type,
                   COUNT(*) AS order_count,
                   COALESCE(SUM(total), 0.00) AS revenue
            FROM orders
            WHERE vendor_id = ?
              AND created_at >= ? AND created_at < ?
              AND status IN ('CONFIRMED', 'PAID', 'PLACED', 'PREPARING', 'READY', 'OUT_FOR_DELIVERY', 'DELIVERED')
            GROUP BY fulfillment_type
            """.trimIndent(),
            { result, _ ->
                FulfillmentRevenueAggregate(
                    fulfillmentType = FulfillmentType.valueOf(result.getString("fulfillment_type")),
                    orderCount = result.getLong("order_count"),
                    revenue = result.getBigDecimal("revenue") ?: BigDecimal.ZERO
                )
            },
            vendorId,
            start,
            endExclusive
        )

    fun findCompletedOrderValues(vendorId: Long, start: Timestamp, endExclusive: Timestamp): List<OrderValueRecord> =
        jdbcTemplate.query(
            """
            SELECT created_at, total
            FROM orders
            WHERE vendor_id = ?
              AND created_at >= ? AND created_at < ?
              AND status IN ('CONFIRMED', 'PAID', 'PLACED', 'PREPARING', 'READY', 'OUT_FOR_DELIVERY', 'DELIVERED')
            ORDER BY created_at ASC, id ASC
            """.trimIndent(),
            { result, _ ->
                OrderValueRecord(
                    createdAt = result.getTimestamp("created_at").toInstant(),
                    total = result.getBigDecimal("total")
                )
            },
            vendorId,
            start,
            endExclusive
        )
}
