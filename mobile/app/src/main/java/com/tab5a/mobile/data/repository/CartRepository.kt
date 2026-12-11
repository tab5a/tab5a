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
        try {
            return cartApi.getCart()
        } catch (ex: HttpException) {
            throw RuntimeException(extractErrorMessage(ex))
        }
    }

    open suspend fun addItem(
        menuItemId: Long,
        quantity: Int = 1,
        replaceExistingCart: Boolean = false,
        optionIds: List<Long> = emptyList()
    ): CartDto {
        try {
            return cartApi.addItem(
                AddCartItemRequestDto(
                    menuItemId = menuItemId,
                    quantity = quantity,
                    replaceExistingCart = replaceExistingCart,
                    optionIds = optionIds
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
        try {
            val response = cartApi.clearCart()
            if (!response.isSuccessful) {
                throw RuntimeException(extractErrorMessageFromResponse(response.code(), response.errorBody()?.string()))
            }
        } catch (ex: HttpException) {
            throw RuntimeException(extractErrorMessage(ex))
        }
    }

    private fun extractErrorMessage(ex: HttpException): String {
        val code = ex.code()
        val raw = runCatching { ex.response()?.errorBody()?.string() }.getOrNull().orEmpty()
        val msg = Regex(""""message"\s*:\s*"([^"]+)"""").find(raw)?.groupValues?.getOrNull(1)
        val serverMessage = msg ?: ex.message() ?: "Unknown error"
        return extractErrorMessageFromResponse(code, raw).let {
            if (it != "Unknown error") it else serverMessage
        }
    }

    private fun extractErrorMessageFromResponse(code: Int, rawBody: String?): String {
        return when (code) {
            in 400..499 -> {
                // Client errors: show server message
                val msg = Regex(""""message"\s*:\s*"([^"]+)"""").find(rawBody.orEmpty())?.groupValues?.getOrNull(1)
                msg ?: "Request failed (${code})"
            }
            in 500..599 -> "Something went wrong on our end. Please try again later."
            else -> "Network error. Please check your connection and try again."
        }
    }
}
