package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

data class AddCartItemRequestDto(
    val menuItemId: Long,
    val quantity: Int = 1,
    val replaceExistingCart: Boolean = false,
    // CART-06: options picked on the dish page
    val optionIds: List<Long> = emptyList()
)

data class UpdateCartItemQuantityRequestDto(
    val quantity: Int
)

data class CartItemDto(
    val id: Long,
    val menuItemId: Long,
    val name: String,
    val description: String = "",
    val unitPrice: Double,
    val quantity: Int,
    val lineTotal: Double,
    val maxQuantityPerOrder: Int? = null,
    val dailyBatchLimit: Int? = null,
    val remainingDailyPortions: Int? = null,
    val isSoldOut: Boolean = false,
    val isAvailable: Boolean = true,
    val imageKey: String? = null,
    // CART-06: options on this line (unitPrice already includes their extras); null from older servers
    val options: List<CartItemOptionDto>? = null
)

data class CartItemOptionDto(
    val id: Long,
    val name: String,
    val groupName: String = "",
    val extraPrice: Double = 0.0
)

data class CartDto(
    val id: Long? = null,
    val vendorId: Long? = null,
    val kitchenName: String? = null,
    val neighborhoodArea: String? = null,
    val etaMinMinutes: Int = 35,
    val etaMaxMinutes: Int = 45,
    val items: List<CartItemDto> = emptyList(),
    val itemCount: Int = 0,
    val subtotal: Double = 0.0,
    // ORD-01 (TAB-311): null for an empty cart
    val availability: KitchenAvailabilityDto? = null
)

data class CartConflictErrorDto(
    val status: Int = 409,
    val code: String = "DIFFERENT_KITCHEN",
    val currentVendorId: Long = 0L,
    val currentKitchenName: String = "another kitchen",
    val message: String = ""
)

interface CartApi {
    @GET("/api/cart")
    suspend fun getCart(): CartDto

    @POST("/api/cart/items")
    suspend fun addItem(@Body request: AddCartItemRequestDto): CartDto

    @PATCH("/api/cart/items/{itemId}")
    suspend fun updateItemQuantity(
        @Path("itemId") itemId: Long,
        @Body request: UpdateCartItemQuantityRequestDto
    ): CartDto

    @DELETE("/api/cart/items/{itemId}")
    suspend fun removeItem(@Path("itemId") itemId: Long): CartDto

    @DELETE("/api/cart")
    suspend fun clearCart(): Response<Unit>
}
