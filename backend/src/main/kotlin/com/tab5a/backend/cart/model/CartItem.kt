package com.tab5a.backend.cart.model

import jakarta.persistence.CollectionTable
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
@Table(name = "cart_items")
class CartItem(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    val cart: Cart,

    @Column(name = "menu_item_id", nullable = false)
    val menuItemId: Long,

    // CART-06: the options picked for this line; the same dish with other options is another line
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cart_item_options", joinColumns = [JoinColumn(name = "cart_item_id")])
    @Column(name = "option_id", nullable = false)
    val optionIds: MutableSet<Long> = mutableSetOf(),

    // sorted option ids ("3,7", "" for none); unique per cart and dish
    @Column(name = "options_key", nullable = false)
    val optionsKey: String = optionsKeyOf(optionIds),

    @Column(nullable = false)
    var quantity: Int,

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    var unitPrice: BigDecimal,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

/** The line key for a set of options: sorted ids joined by commas, "" for none. */
fun optionsKeyOf(optionIds: Collection<Long>): String = optionIds.sorted().joinToString(",")
