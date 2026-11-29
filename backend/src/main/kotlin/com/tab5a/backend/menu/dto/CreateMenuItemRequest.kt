package com.tab5a.backend.menu.dto

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.math.BigDecimal

// menu-01: request payload for creating a vendor menu item
data class CreateMenuItemRequest(
    @field:NotBlank(message = "Dish name is required")
    @field:Size(max = 120, message = "Dish name must be at most 120 characters")
    val name: String,

    @field:Size(max = 300, message = "Description must be at most 300 characters")
    val description: String = "",

    @field:DecimalMin(value = "0.01", message = "Price must be greater than zero")
    val price: BigDecimal,

    @field:Min(value = 1, message = "Prep time must be at least 1 minute")
    val prepTimeMinutes: Int = 30,

    @field:NotBlank(message = "Category is required")
    @field:Size(max = 60, message = "Category must be at most 60 characters")
    val category: String = "Single Portions",

    val imageKey: String? = null,

    @field:Min(value = 1, message = "Max quantity per order must be at least 1")
    val maxQuantityPerOrder: Int? = null,

    val isAvailable: Boolean = true
)
