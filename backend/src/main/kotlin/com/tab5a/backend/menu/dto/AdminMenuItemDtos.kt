package com.tab5a.backend.menu.dto

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.menu.model.MenuItem
import java.math.BigDecimal
import java.time.Instant

data class AdminMenuItemResponse(
    val id: Long,
    val name: String,
    val description: String,
    val price: BigDecimal,
    val category: String,
    val imageUrl: String?,
    val isAvailable: Boolean,
    val isSoldOut: Boolean,
    val createdAt: Instant,
    val kitchenId: Long?,
    val kitchenName: String?,
    val vendorId: Long,
    val vendorName: String?,
    val vendorEmail: String?
) {
    companion object {
        fun from(
            item: MenuItem,
            kitchen: Kitchen?,
            vendor: User?,
            imageUrl: String?
        ) = AdminMenuItemResponse(
            id = item.id,
            name = item.name,
            description = item.description,
            price = item.price,
            category = item.category,
            imageUrl = imageUrl,
            isAvailable = item.isAvailable,
            isSoldOut = item.isSoldOut,
            createdAt = item.createdAt,
            kitchenId = kitchen?.id,
            kitchenName = kitchen?.name,
            vendorId = item.vendorId,
            vendorName = vendor?.name?.takeIf(String::isNotBlank),
            vendorEmail = vendor?.email
        )
    }
}

data class AdminMenuItemPageResponse(
    val content: List<AdminMenuItemResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)
