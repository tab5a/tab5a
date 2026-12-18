package com.tab5a.backend.checkout.dto

import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import java.math.BigDecimal
import java.time.Instant

/** One row of the customer's Orders tab (ORD-05, TAB-322). */
data class CustomerOrderSummary(
    val id: Long,
    val kitchenName: String,
    val status: OrderStatus,
    /** Still moving (placed, preparing, ready, on the way): shown on top. */
    val active: Boolean,
    val paymentMethodId: String,
    val paymentStatus: PaymentStatus,
    val total: BigDecimal,
    val itemCount: Int,
    val placedAt: Instant?,
    val promisedAt: Instant?
)

/** A page of the customer's orders: active first, then newest first. */
data class CustomerOrderPage(
    val items: List<CustomerOrderSummary>,
    val page: Int,
    val size: Int,
    val hasMore: Boolean
)

/** The tracking screen (ORD-05, TAB-322). Times are UTC. */
data class CustomerOrderDetail(
    val id: Long,
    val status: OrderStatus,
    val kitchenName: String,
    /** Only once the kitchen has accepted the order. */
    val kitchenPhone: String?,
    val items: List<CustomerOrderItem>,
    val subtotal: BigDecimal,
    val deliveryFee: BigDecimal,
    val total: BigDecimal,
    val paymentMethodId: String,
    val paymentStatus: PaymentStatus,
    val address: String,
    val buildingFloor: String?,
    val notes: String?,
    val placedAt: Instant?,
    /** The cancel button counts down to this; after it the kitchen has the order. */
    val sentToKitchenAt: Instant?,
    val acceptedAt: Instant?,
    /** "Arrives around …". */
    val promisedAt: Instant?,
    val deliveredAt: Instant?,
    /** Why it was rejected, cancelled or refused, and by whom. */
    val reasonCode: String?,
    val reasonNote: String?,
    val cancelledBy: OrderActor?,
    /** Each status the order reached, oldest first. */
    val history: List<OrderStatusStep>,
    /** The server's clock, so the app's countdown doesn't depend on the phone's clock being right. */
    val serverTime: Instant
)

data class CustomerOrderItem(
    val name: String,
    val quantity: Int,
    val optionsText: String?,
    val totalPrice: BigDecimal
)

data class OrderStatusStep(
    val status: OrderStatus,
    val at: Instant
)
