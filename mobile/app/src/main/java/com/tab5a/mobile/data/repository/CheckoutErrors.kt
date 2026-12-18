package com.tab5a.mobile.data.repository

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import retrofit2.HttpException

/**
 * CART-05 (TAB-307): checkout was refused. [code] is the backend's error code (KITCHEN_UNAVAILABLE,
 * ITEM_UNAVAILABLE, OUT_OF_RANGE, ...) and the other fields are its details, when it sent them.
 */
class CheckoutException(
    val code: String?,
    message: String,
    /** ITEM_UNAVAILABLE: the dishes that can't be ordered any more. */
    val items: List<String> = emptyList(),
    /** KITCHEN_UNAVAILABLE: Cairo time "HH:mm" the kitchen opens, when closed by its hours. */
    val opensAt: String? = null,
    /** KITCHEN_UNAVAILABLE: ISO instant the kitchen stops being busy. */
    val busyUntil: String? = null,
    /** OUT_OF_RANGE: how far the kitchen delivers. */
    val maxDeliveryKm: Double? = null
) : RuntimeException(message)

/** Reads the backend's `{ code, message, ...details }` error body. */
internal fun HttpException.toCheckoutException(): CheckoutException {
    val body = runCatching { response()?.errorBody()?.string() }.getOrNull().orEmpty()
    val json = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
    val availability = json?.get("availability")?.takeIf { it.isJsonObject }?.asJsonObject
    return CheckoutException(
        code = json.string("code"),
        message = json.string("message") ?: "Something went wrong (error ${code()}). Please try again.",
        items = json?.get("items")?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { item -> item.takeIf { it.isJsonPrimitive }?.asString }
            .orEmpty(),
        opensAt = availability.string("opensAt"),
        busyUntil = availability.string("busyUntil"),
        maxDeliveryKm = json?.get("maxDeliveryKm")?.takeIf { it.isJsonPrimitive }
            ?.let { runCatching { it.asDouble }.getOrNull() }
    )
}

private fun JsonObject?.string(name: String): String? =
    this?.get(name)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
