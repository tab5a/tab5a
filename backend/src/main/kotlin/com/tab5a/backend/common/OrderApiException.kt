package com.tab5a.backend.common

import org.springframework.http.HttpStatus

/**
 * An order / checkout error the app needs to tell apart (CART-05). Rendered by [GlobalExceptionHandler] as
 * `{ "code": ..., "message": ..., ...details }`, e.g. `ORDER_STATUS_CHANGED`, `KITCHEN_UNAVAILABLE`.
 */
class OrderApiException(
    val status: HttpStatus,
    val code: String,
    override val message: String,
    val details: Map<String, Any?> = emptyMap()
) : RuntimeException(message)
