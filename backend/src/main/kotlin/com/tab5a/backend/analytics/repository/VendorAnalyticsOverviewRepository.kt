package com.tab5a.backend.analytics.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.sql.Timestamp
import java.time.Instant

data class DeliveredRevenueSummary(
    val orderCount: Long,
    val totalSubtotal: BigDecimal
)

data class DeliveredDishProfitAggregate(
    val menuItemId: Long,
    val dishName: String,
    val quantitySold: Long,
    val orderCount: Long,
    val revenue: BigDecimal,
    val revenueWithCost: BigDecimal,
    val totalCost: BigDecimal
)

data class DeliveredOrderSubtotalRecord(
    val createdAt: Instant,
    val subtotal: BigDecimal
)

data class DishCoOccurrenceAggregate(
    val firstMenuItemId: Long,
    val firstDishName: String,
    val secondMenuItemId: Long,
    val secondDishName: String,
    val pairOrderCount: Long
)

/**
 * Additive analytics queries supporting MoM/YoY overview, COGS-backed profit comparison,
 * monthly growth trends, and market-basket co-occurrence without altering existing
 * VendorAnalyticsRepository queries.
 */
@Repository
class VendorAnalyticsOverviewRepository(
    private val jdbcTemplate: JdbcTemplate
) {
    fun findDeliveredRevenueSummary(
        vendorId: Long,
        start: Timestamp,
        endExclusive: Timestamp
    ): DeliveredRevenueSummary =
        jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*) AS order_count,
                   COALESCE(SUM(subtotal), 0.00) AS total_subtotal
            FROM orders
            WHERE vendor_id = ?
              AND status = 'DELIVERED'
              AND COALESCE(delivered_at, created_at) >= ?
              AND COALESCE(delivered_at, created_at) < ?
            """.trimIndent(),
            { rs, _ ->
                DeliveredRevenueSummary(
                    orderCount = rs.getLong("order_count"),
                    totalSubtotal = rs.getBigDecimal("total_subtotal") ?: BigDecimal.ZERO
                )
            },
            vendorId,
            start,
            endExclusive
        )!!

    fun findDeliveredDishProfitAggregates(
        vendorId: Long,
        start: Timestamp,
        endExclusive: Timestamp
    ): List<DeliveredDishProfitAggregate> =
        jdbcTemplate.query(
            """
            SELECT oi.menu_item_id AS menu_item_id,
                   COALESCE(MAX(mi.name), MAX(oi.menu_item_name)) AS dish_name,
                   COALESCE(SUM(oi.quantity), 0) AS quantity_sold,
                   COUNT(DISTINCT o.id) AS order_count,
                   COALESCE(SUM(oi.total_price), 0.00) AS revenue,
                   COALESCE(SUM(CASE WHEN COALESCE(oi.unit_cost, mi.cost_price) IS NOT NULL THEN oi.total_price ELSE 0.00 END), 0.00) AS revenue_with_cost,
                   COALESCE(SUM(CASE WHEN COALESCE(oi.unit_cost, mi.cost_price) IS NOT NULL THEN COALESCE(oi.unit_cost, mi.cost_price) * oi.quantity ELSE 0.00 END), 0.00) AS total_cost
            FROM order_items oi
            INNER JOIN orders o ON o.id = oi.order_id
            LEFT JOIN menu_items mi ON mi.id = oi.menu_item_id
            WHERE o.vendor_id = ?
              AND o.status = 'DELIVERED'
              AND COALESCE(o.delivered_at, o.created_at) >= ?
              AND COALESCE(o.delivered_at, o.created_at) < ?
            GROUP BY oi.menu_item_id
            ORDER BY quantity_sold DESC, revenue DESC, dish_name ASC, oi.menu_item_id ASC
            """.trimIndent(),
            { rs, _ ->
                DeliveredDishProfitAggregate(
                    menuItemId = rs.getLong("menu_item_id"),
                    dishName = rs.getString("dish_name") ?: "Dish",
                    quantitySold = rs.getLong("quantity_sold"),
                    orderCount = rs.getLong("order_count"),
                    revenue = rs.getBigDecimal("revenue") ?: BigDecimal.ZERO,
                    revenueWithCost = rs.getBigDecimal("revenue_with_cost") ?: BigDecimal.ZERO,
                    totalCost = rs.getBigDecimal("total_cost") ?: BigDecimal.ZERO
                )
            },
            vendorId,
            start,
            endExclusive
        )

    fun findDeliveredOrderSubtotals(
        vendorId: Long,
        start: Timestamp,
        endExclusive: Timestamp
    ): List<DeliveredOrderSubtotalRecord> =
        jdbcTemplate.query(
            """
            SELECT COALESCE(delivered_at, created_at) AS event_at, subtotal
            FROM orders
            WHERE vendor_id = ?
              AND status = 'DELIVERED'
              AND COALESCE(delivered_at, created_at) >= ?
              AND COALESCE(delivered_at, created_at) < ?
            ORDER BY event_at ASC, id ASC
            """.trimIndent(),
            { rs, _ ->
                DeliveredOrderSubtotalRecord(
                    createdAt = rs.getTimestamp("event_at").toInstant(),
                    subtotal = rs.getBigDecimal("subtotal") ?: BigDecimal.ZERO
                )
            },
            vendorId,
            start,
            endExclusive
        )

    fun countMultiItemDeliveredOrders(
        vendorId: Long,
        start: Timestamp,
        endExclusive: Timestamp
    ): Long =
        jdbcTemplate.queryForObject(
            """
            SELECT COUNT(*) FROM (
                SELECT oi.order_id
                FROM order_items oi
                INNER JOIN orders o ON o.id = oi.order_id
                WHERE o.vendor_id = ?
                  AND o.status = 'DELIVERED'
                  AND COALESCE(o.delivered_at, o.created_at) >= ?
                  AND COALESCE(o.delivered_at, o.created_at) < ?
                GROUP BY oi.order_id
                HAVING COUNT(DISTINCT oi.menu_item_id) >= 2
            ) multi_orders
            """.trimIndent(),
            Long::class.java,
            vendorId,
            start,
            endExclusive
        ) ?: 0L

    fun findFrequentlyOrderedTogether(
        vendorId: Long,
        start: Timestamp,
        endExclusive: Timestamp,
        limit: Int
    ): List<DishCoOccurrenceAggregate> =
        jdbcTemplate.query(
            """
            SELECT a.menu_item_id AS first_id,
                   COALESCE(MAX(ma.name), MAX(a.dish_name)) AS first_name,
                   b.menu_item_id AS second_id,
                   COALESCE(MAX(mb.name), MAX(b.dish_name)) AS second_name,
                   COUNT(*) AS pair_count
            FROM (
                SELECT oi.order_id, oi.menu_item_id, MAX(oi.menu_item_name) AS dish_name
                FROM order_items oi
                INNER JOIN orders o ON o.id = oi.order_id
                WHERE o.vendor_id = ?
                  AND o.status = 'DELIVERED'
                  AND COALESCE(o.delivered_at, o.created_at) >= ?
                  AND COALESCE(o.delivered_at, o.created_at) < ?
                GROUP BY oi.order_id, oi.menu_item_id
            ) a
            INNER JOIN (
                SELECT oi.order_id, oi.menu_item_id, MAX(oi.menu_item_name) AS dish_name
                FROM order_items oi
                INNER JOIN orders o ON o.id = oi.order_id
                WHERE o.vendor_id = ?
                  AND o.status = 'DELIVERED'
                  AND COALESCE(o.delivered_at, o.created_at) >= ?
                  AND COALESCE(o.delivered_at, o.created_at) < ?
                GROUP BY oi.order_id, oi.menu_item_id
            ) b ON a.order_id = b.order_id AND a.menu_item_id < b.menu_item_id
            LEFT JOIN menu_items ma ON ma.id = a.menu_item_id
            LEFT JOIN menu_items mb ON mb.id = b.menu_item_id
            GROUP BY a.menu_item_id, b.menu_item_id
            ORDER BY pair_count DESC, first_name ASC, second_name ASC
            LIMIT ?
            """.trimIndent(),
            { rs, _ ->
                DishCoOccurrenceAggregate(
                    firstMenuItemId = rs.getLong("first_id"),
                    firstDishName = rs.getString("first_name") ?: "Dish",
                    secondMenuItemId = rs.getLong("second_id"),
                    secondDishName = rs.getString("second_name") ?: "Dish",
                    pairOrderCount = rs.getLong("pair_count")
                )
            },
            vendorId, start, endExclusive,
            vendorId, start, endExclusive,
            limit
        )
}
