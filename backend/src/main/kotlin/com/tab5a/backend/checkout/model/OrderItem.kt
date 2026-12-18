package com.tab5a.backend.checkout.model

import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant

@Entity
@Table(name = "order_items")
class OrderItem(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    val order: Order,

    @Column(name = "menu_item_id", nullable = false)
    val menuItemId: Long,

    @Column(name = "menu_item_name", nullable = false, length = 200)
    val menuItemName: String,

    // The options picked for this line
    @ElementCollection(fetch = FetchType.EAGER)
    @jakarta.persistence.CollectionTable(name = "order_item_options", joinColumns = [JoinColumn(name = "order_item_id")])
    @Column(name = "option_id", nullable = false)
    val optionIds: MutableSet<Long> = mutableSetOf(),

    // The chosen options as text ("Large, Extra cheese"), kept so the kitchen still sees them if the menu changes.
    @Column(name = "options_text", length = 500)
    val optionsText: String? = null,

    @Column(nullable = false)
    var quantity: Int,

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    var unitPrice: BigDecimal,

    @Column(name = "total_price", nullable = false, precision = 10, scale = 2)
    val totalPrice: BigDecimal,

    // snapshot of MenuItem.costPrice at checkout time (nullable when unset)
    @Column(name = "unit_cost", precision = 10, scale = 2)
    val unitCost: BigDecimal? = null,

    // true when the customer purchased this item using an active flash offer price
    @Column(name = "is_offer", nullable = false)
    val isOffer: Boolean = false,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)