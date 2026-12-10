package com.tab5a.backend.menu.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal

/** One choice inside an option group, e.g. "Large" (+40 EGP). */
@Entity
@Table(name = "menu_item_options")
class MenuItemOption(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "group_id", nullable = false)
    val groupId: Long,

    @Column(nullable = false, length = 60)
    var name: String,

    @Column(name = "extra_price", nullable = false, precision = 10, scale = 2)
    var extraPrice: BigDecimal = BigDecimal.ZERO,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = 0
)
