package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.Part

// menu-01: request payload for POST /api/vendor/menu-items
data class CreateMenuItemRequestDto(
    val name: String,
    val description: String = "",
    val price: Double,
    val category: String = "Single Portions",
    val imageKey: String? = null,
    val maxQuantityPerOrder: Int? = null,
    val isAvailable: Boolean = true
)

// menu-02: request payload for PUT /api/vendor/menu-items/{id}
data class UpdateMenuItemRequestDto(
    val name: String,
    val description: String = "",
    val price: Double,
    val category: String = "Single Portions",
    val imageKey: String? = null,
    val maxQuantityPerOrder: Int? = null,
    val isAvailable: Boolean = true
)

// menu-10: item returned by GET /api/vendor/menu-items
data class MenuItemDto(
    val id: Long,
    val name: String,
    val description: String,
    val price: Double,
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

// IMG-01 Validate uploaded image
data class ImageValidationResponseDto(
    val message: String,
    val contentType: String,
    val width: Int,
    val height: Int
)

interface VendorMenuApi {
    @GET("/api/vendor/menu-items")
    suspend fun getMenuItems(): List<MenuItemDto>

    @POST("/api/vendor/menu-items")
    suspend fun createMenuItem(@Body request: CreateMenuItemRequestDto): MenuItemDto

    @PUT("/api/vendor/menu-items/{id}")
    suspend fun updateMenuItem(
        @Path("id") id: Long,
        @Body request: UpdateMenuItemRequestDto
    ): MenuItemDto

    @DELETE("/api/vendor/menu-items/{id}")
    suspend fun deleteMenuItem(@Path("id") id: Long): Response<Unit>

    @Multipart
    @POST("/api/vendor/menu-items/{id}/image")
    suspend fun uploadMenuItemImage(
        @Path("id") id: Long,
        @Part file: MultipartBody.Part
    ): ImageValidationResponseDto
}
