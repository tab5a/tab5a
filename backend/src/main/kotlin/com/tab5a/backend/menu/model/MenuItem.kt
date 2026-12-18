package com.tab5a.backend.menu.model

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant

@Entity
@Table(name = "menu_items")
class MenuItem(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "vendor_id", nullable = false)
    val vendorId: Long,

    @Column(nullable = false, length = 120)
    var name: String,

    @Column(nullable = false, length = 300)
    var description: String = "",

    @Column(nullable = false, precision = 10, scale = 2)
    var price: BigDecimal,

    // optional ingredient / COGS cost per unit for vendor margin analytics
    @Column(name = "cost_price", precision = 10, scale = 2)
    var costPrice: BigDecimal? = null,

    // KIT-04 offers: only active while offerPrice < price and offerEndsAt is null or in the future (UTC)
    @Column(name = "offer_price", precision = 10, scale = 2)
    var offerPrice: BigDecimal? = null,

    @Column(name = "offer_ends_at")
    var offerEndsAt: Instant? = null,

    @Column(nullable = false, length = 60)
    var category: String = "Single Portions",

    // populated by menu images epic (TAB-16)
    @Column(name = "image_key", length = 512)
    var imageKey: String? = null,

    @Column(name = "thumbnail_key", length = 512)
    var thumbnailKey: String? = null,

    @Column(name = "max_quantity_per_order")
    var maxQuantityPerOrder: Int? = null,

    @Column(name = "daily_batch_limit")
    var dailyBatchLimit: Int? = null,

    @Column(name = "is_sold_out", nullable = false)
    var isSoldOut: Boolean = false,

    @Column(name = "is_available", nullable = false)
    var isAvailable: Boolean = true,

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "menu_item_allergens", joinColumns = [JoinColumn(name = "menu_item_id")])
    @Enumerated(EnumType.STRING)
    @Column(name = "allergen", nullable = false, length = 30)
    var allergens: MutableSet<AllergenTag> = mutableSetOf(),

    // soft-delete timestamp so past orders keep referencing the item
    @Column(name = "deleted_at")
    var deletedAt: Instant? = null,

    // optimistic locking version for concurrent edit detection
    @Version
    @Column(nullable = false)
    var version: Long = 0,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
) {
    val isDeleted: Boolean
        get() = deletedAt != null
}
