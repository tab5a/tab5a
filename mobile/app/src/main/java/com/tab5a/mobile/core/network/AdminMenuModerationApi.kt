package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Path
import retrofit2.http.Query

data class AdminMenuItemDto(
    val id: Long,
    val name: String,
    val description: String,
    val price: Double,
    val category: String,
    val imageUrl: String? = null,
    val isAvailable: Boolean,
    val isSoldOut: Boolean,
    val createdAt: String,
    val kitchenId: Long? = null,
    val kitchenName: String? = null,
    val vendorId: Long,
    val vendorName: String? = null,
    val vendorEmail: String? = null
)

data class AdminMenuItemPageDto(
    val content: List<AdminMenuItemDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

data class AdminRemoveMenuItemRequestDto(val reason: String)

interface AdminMenuModerationApi {
    @GET("/api/admin/menu-items")
    suspend fun listMenuItems(
        @Query("search") search: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): Response<AdminMenuItemPageDto>

    @HTTP(method = "DELETE", path = "/api/admin/menu-items/{id}", hasBody = true)
    suspend fun removeMenuItem(
        @Path("id") menuItemId: Long,
        @Body request: AdminRemoveMenuItemRequestDto
    ): Response<Unit>
}
