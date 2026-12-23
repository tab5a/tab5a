package com.tab5a.backend.menu.dto

import com.tab5a.backend.menu.model.AllergenTag
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant

// menu-02: request payload for updating an existing vendor menu item
data class UpdateMenuItemRequest(
    @field:NotBlank(message = "Dish name is required")
    @field:Size(max = 120, message = "Dish name must be at most 120 characters")
    val name: String,

    @field:Size(max = 300, message = "Description must be at most 300 characters")
    val description: String = "",

    @field:DecimalMin(value = "0.01", message = "Price must be greater than zero")
    val price: BigDecimal,

    @field:DecimalMin(value = "0.01", message = "Offer price must be greater than zero")
    val offerPrice: BigDecimal? = null,

    val offerEndsAt: Instant? = null,

    @field:NotBlank(message = "Category is required")
    @field:Size(max = 60, message = "Category must be at most 60 characters")
    val category: String = "Single Portions",

    val imageKey: String? = null,

    @field:Min(value = 1, message = "Max quantity per order must be at least 1")
    val maxQuantityPerOrder: Int? = null,

    @field:Min(value = 1, message = "Daily preparation limit must be at least 1")
    val dailyBatchLimit: Int? = null,

    val isAvailable: Boolean = true,

    val allergens: Set<AllergenTag> = emptySet(),

    // optimistic locking version sent by client for conflict detection (menu-09)
    val version: Long? = null,

    @field:DecimalMin(value = "0.00", message = "Cost price must be zero or greater")
    val costPrice: BigDecimal? = null
)
