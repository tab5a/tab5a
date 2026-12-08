package com.tab5a.backend.menu.dto

import com.tab5a.backend.menu.model.AllergenTag
import com.tab5a.backend.menu.model.MenuItem
import java.math.BigDecimal
import java.time.Instant

data class MenuItemResponse(
    val id: Long,
    val name: String,
    val description: String,
    val price: BigDecimal,
    val category: String,
    val imageKey: String?,
    val maxQuantityPerOrder: Int?,
    val isSoldOut: Boolean,
    val isAvailable: Boolean,
    val allergens: Set<AllergenTag> = emptySet(),
    val version: Long,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    companion object {
        fun from(item: MenuItem): MenuItemResponse = MenuItemResponse(
            id = item.id,
            name = item.name,
            description = item.description,
            price = item.price,
            category = item.category,
            imageKey = item.imageKey,
            maxQuantityPerOrder = item.maxQuantityPerOrder,
            isSoldOut = item.isSoldOut,
            isAvailable = item.isAvailable,
            allergens = item.allergens.toSet(),
            version = item.version,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt
        )
    }
}
