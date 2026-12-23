package com.tab5a.backend.menu.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.time.LocalDate

@Entity
@Table(
    name = "menu_item_daily_batches",
    uniqueConstraints = [
        UniqueConstraint(
            name = "uq_menu_item_daily_batches_item_date",
            columnNames = ["menu_item_id", "business_date"]
        )
    ],
    indexes = [Index(name = "idx_menu_item_daily_batches_date", columnList = "business_date")]
)
class MenuItemDailyBatch(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "menu_item_id", nullable = false)
    val menuItemId: Long,

    @Column(name = "business_date", nullable = false)
    val businessDate: LocalDate,

    @Column(name = "daily_limit")
    var dailyLimit: Int? = null,

    @Column(name = "reserved_portions", nullable = false)
    var reservedPortions: Int = 0,

    @Column(name = "batch_start_time")
    var batchStartTime: Instant? = null,

    @Column(name = "sellout_time")
    var selloutTime: Instant? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

data class DailyBatchSnapshot(
    val dailyBatchLimit: Int?,
    val portionsOrderedToday: Int,
    val remainingDailyPortions: Int?,
    val batchStartTime: Instant?,
    val selloutTime: Instant?
) {
    val isDailyLimitReached: Boolean
        get() = dailyBatchLimit != null && remainingDailyPortions == 0
}
