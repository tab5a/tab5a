package com.tab5a.mobile.core.network

import retrofit2.http.GET

// menu-10: item returned by GET /api/vendor/menu-items
data class MenuItemDto(
    val id: Long,
    val name: String,
    val description: String,
    val price: Double,
    val prepTimeMinutes: Int,
    val category: String,
    // populated by menu images epic (TAB-16)
    val imageKey: String?,
    val maxQuantityPerOrder: Int?,
    val isSoldOut: Boolean,
    val isAvailable: Boolean,
    val version: Long,
    val createdAt: String,
    val updatedAt: String
)

interface VendorMenuApi {
    @GET("/api/vendor/menu-items")
    suspend fun getMenuItems(): List<MenuItemDto>
}
