package com.tab5a.backend.menu.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

/**
 * A group of choices on a menu item, e.g. "Size" (required, pick 1) or "Extras" (optional, up to 3).
 * Rules (also enforced by DB checks): a required group has minSelect >= 1, and minSelect <= maxSelect.
 */
@Entity
@Table(name = "menu_item_option_groups")
class MenuItemOptionGroup(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "menu_item_id", nullable = false)
    val menuItemId: Long,

    @Column(nullable = false, length = 60)
    var name: String,

    @Column(name = "is_required", nullable = false)
    var isRequired: Boolean = false,

    @Column(name = "min_select", nullable = false)
    var minSelect: Int = 0,

    @Column(name = "max_select", nullable = false)
    var maxSelect: Int = 1,

    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = 0
)
