package com.tab5a.backend.menu.dto

import com.tab5a.backend.menu.model.AllergenTag
import com.tab5a.backend.menu.model.DailyBatchSnapshot
import com.tab5a.backend.menu.model.MenuItem
import java.math.BigDecimal
import java.time.Instant

data class MenuItemResponse(
    val id: Long,
    val name: String,
    val description: String,
    val price: BigDecimal,
    val offerPrice: BigDecimal? = null,
    val offerEndsAt: Instant? = null,
    val category: String,
    val imageUrl: String?,
    val thumbnailUrl: String?,
    val maxQuantityPerOrder: Int?,
    val dailyBatchLimit: Int?,
    val portionsOrderedToday: Int,
    val remainingDailyPortions: Int?,
    val batchStartTime: Instant?,
    val selloutTime: Instant?,
    val isSoldOut: Boolean,
    val isManuallySoldOut: Boolean,
    val isAvailable: Boolean,
    val allergens: Set<AllergenTag> = emptySet(),
    val version: Long,
    val createdAt: Instant,
    val updatedAt: Instant,
    val costPrice: BigDecimal? = null
) {
    companion object {
        fun from(
            item: MenuItem,
            imageUrl: String? = null,
            thumbnailUrl: String? = null,
            dailyBatch: DailyBatchSnapshot? = null
        ): MenuItemResponse = MenuItemResponse(
            id = item.id,
            name = item.name,
            description = item.description,
            price = item.price,
            offerPrice = item.offerPrice,
            offerEndsAt = item.offerEndsAt,
            category = item.category,
            imageUrl = imageUrl,
            thumbnailUrl = thumbnailUrl,
            maxQuantityPerOrder = item.maxQuantityPerOrder,
            dailyBatchLimit = dailyBatch?.dailyBatchLimit ?: item.dailyBatchLimit,
            portionsOrderedToday = dailyBatch?.portionsOrderedToday ?: 0,
            remainingDailyPortions = dailyBatch?.remainingDailyPortions,
            batchStartTime = dailyBatch?.batchStartTime,
            selloutTime = dailyBatch?.selloutTime,
            isSoldOut = item.isSoldOut || !item.isAvailable || dailyBatch?.isDailyLimitReached == true,
            isManuallySoldOut = item.isSoldOut,
            isAvailable = item.isAvailable,
            allergens = item.allergens.toSet(),
            version = item.version,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt,
            costPrice = item.costPrice
        )
    }
}
