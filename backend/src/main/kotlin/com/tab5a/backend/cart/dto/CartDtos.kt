package com.tab5a.backend.cart.dto

import jakarta.validation.constraints.Min
import com.tab5a.backend.discovery.dto.KitchenAvailabilityResponse
import java.math.BigDecimal

data class AddCartItemRequest(
    val menuItemId: Long,
    @field:Min(value = 1, message = "Quantity must be at least 1")
    val quantity: Int = 1,
    val replaceExistingCart: Boolean = false,
    // CART-06: options picked on the dish page; checked against the dish's option groups
    val optionIds: List<Long> = emptyList()
)

data class UpdateCartItemQuantityRequest(
    val quantity: Int
)

data class CartItemResponse(
    val id: Long,
    val menuItemId: Long,
    val name: String,
    val description: String,
    val unitPrice: BigDecimal,
    val quantity: Int,
    val lineTotal: BigDecimal,
    val maxQuantityPerOrder: Int?,
    val dailyBatchLimit: Int? = null,
    val remainingDailyPortions: Int? = null,
    val isSoldOut: Boolean,
    val isAvailable: Boolean,
    val imageKey: String?,
    // CART-06: the options on this line; unitPrice already includes their extras
    val options: List<CartItemOptionResponse> = emptyList()
)

data class CartItemOptionResponse(
    val id: Long,
    val name: String,
    val groupName: String,
    val extraPrice: BigDecimal
)

data class CartResponse(
    val id: Long?,
    val vendorId: Long?,
    val kitchenName: String?,
    val neighborhoodArea: String?,
    val etaMinMinutes: Int,
    val etaMaxMinutes: Int,
    val items: List<CartItemResponse>,
    val itemCount: Int,
    val subtotal: BigDecimal,
    // ORD-01 (TAB-311): whether the cart's kitchen takes orders right now; null for an empty cart
    val availability: KitchenAvailabilityResponse? = null
) {
    companion object {
        fun empty() = CartResponse(
            id = null,
            vendorId = null,
            kitchenName = null,
            neighborhoodArea = null,
            etaMinMinutes = 25,
            etaMaxMinutes = 40,
            items = emptyList(),
            itemCount = 0,
            subtotal = BigDecimal.ZERO
        )
    }
}

data class CartConflictErrorResponse(
    val status: Int = 409,
    val code: String = "DIFFERENT_KITCHEN",
    val currentVendorId: Long,
    val currentKitchenName: String,
    val message: String
)
