package com.tab5a.mobile.data.repository

import com.google.gson.Gson
import com.tab5a.mobile.core.network.AddCartItemRequestDto
import com.tab5a.mobile.core.network.CartApi
import com.tab5a.mobile.core.network.CartConflictErrorDto
import com.tab5a.mobile.core.network.CartDto
import com.tab5a.mobile.core.network.UpdateCartItemQuantityRequestDto
import retrofit2.HttpException

class DifferentKitchenException(
    val currentVendorId: Long,
    val currentKitchenName: String,
    override val message: String
) : RuntimeException(message)

open class CartRepository(
    private val cartApi: CartApi
) {
    private val gson = Gson()

    open suspend fun getCart(): CartDto {
        return cartApi.getCart()
    }

    open suspend fun addItem(
        menuItemId: Long,
        quantity: Int = 1,
        replaceExistingCart: Boolean = false
    ): CartDto {
        try {
            return cartApi.addItem(
                AddCartItemRequestDto(
                    menuItemId = menuItemId,
                    quantity = quantity,
                    replaceExistingCart = replaceExistingCart
                )
            )
        } catch (ex: HttpException) {
            if (ex.code() == 409) {
                val rawBody = ex.response()?.errorBody()?.string()
                val parsed = runCatching {
                    gson.fromJson(rawBody, CartConflictErrorDto::class.java)
                }.getOrNull()
                if (parsed != null && parsed.code == "DIFFERENT_KITCHEN") {
                    throw DifferentKitchenException(
                        currentVendorId = parsed.currentVendorId,
                        currentKitchenName = parsed.currentKitchenName,
                        message = parsed.message.ifBlank {
                            "Your cart already has items from ${parsed.currentKitchenName}."
                        }
                    )
                }
            }
            throw RuntimeException(extractErrorMessage(ex))
        }
    }

    open suspend fun updateItemQuantity(itemId: Long, quantity: Int): CartDto {
        try {
            return cartApi.updateItemQuantity(itemId, UpdateCartItemQuantityRequestDto(quantity))
        } catch (ex: HttpException) {
            throw RuntimeException(extractErrorMessage(ex))
        }
    }

    open suspend fun removeItem(itemId: Long): CartDto {
        try {
            return cartApi.removeItem(itemId)
        } catch (ex: HttpException) {
            throw RuntimeException(extractErrorMessage(ex))
        }
    }

    open suspend fun clearCart() {
        val response = cartApi.clearCart()
        if (!response.isSuccessful) {
            throw RuntimeException("Failed to clear cart (${response.code()})")
        }
    }

    private fun extractErrorMessage(ex: HttpException): String {
        val raw = runCatching { ex.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        val msg = Regex(""""message"\s*:\s*"([^"]+)"""").find(raw)?.groupValues?.getOrNull(1)
        return msg ?: ex.message() ?: "Cart request failed (${ex.code()})"
    }
}
