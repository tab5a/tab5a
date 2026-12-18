package com.tab5a.mobile.data.repository

import com.google.gson.JsonParser
import retrofit2.HttpException

/**
 * The backend said no to an order action: [code] is its error code, e.g. ORDER_STATUS_CHANGED (vendor, ORD-03/04)
 * or CANCEL_WINDOW_CLOSED (customer, ORD-05).
 */
class OrderActionException(val code: String?, message: String) : RuntimeException(message)

/** Runs [call] and turns an HTTP error's `{ code, message }` body into an [OrderActionException]. */
internal suspend fun <T> withErrorCode(call: suspend () -> T): T = try {
    call()
} catch (e: HttpException) {
    val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
    val json = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
    val code = json?.get("code")?.takeIf { it.isJsonPrimitive }?.asString
    val message = json?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
    throw OrderActionException(code, message ?: "Something went wrong. Please try again.")
}
