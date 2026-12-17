package com.tab5a.backend.analytics.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.LocalDate

data class DishSelloutAggregate(
    val menuItemId: Long,
    val dishName: String,
    val soldOutBatches: Int,
    val averageDurationSeconds: Double?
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
}
