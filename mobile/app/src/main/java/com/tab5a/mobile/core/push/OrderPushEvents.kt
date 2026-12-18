package com.tab5a.mobile.core.push

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** A push said order [orderId] changed ([type] is e.g. NEW_ORDER or ORDER_ACCEPTED). Never shown as data. */
data class OrderPush(val type: String, val orderId: Long?)

/**
 * ORD-06 (TAB-329): pushes that arrive while the app is open. Screens that show orders listen and re-fetch from
 * the API, so a late or lost push can never make them show something wrong.
 */
object OrderPushEvents {
    private val _events = MutableSharedFlow<OrderPush>(extraBufferCapacity = 16)
    val events: SharedFlow<OrderPush> = _events.asSharedFlow()

    fun emit(push: OrderPush) {
        _events.tryEmit(push)
    }

    /** Reads `{ type, orderId }` from a push's data (or a tapped notification's extras). */
    fun parse(type: String?, orderId: String?): OrderPush? =
        type?.takeIf { it.isNotBlank() }?.let { OrderPush(it, orderId?.toLongOrNull()) }
}
