package com.tab5a.backend.checkout.dto

import com.tab5a.backend.checkout.model.FulfillmentType
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.menu.model.AllergenTag
import java.math.BigDecimal
import java.time.Instant

/** One order as a card in the vendor's live queue (ORD-02, TAB-313). Times are UTC. */
data class VendorOrderResponse(
    val id: Long,
    val status: OrderStatus,
    /** When it reached the kitchen (the "x min ago" on the card). */
    val sentToKitchenAt: Instant?,
    /** New orders: accept before this. */
    val acceptDeadline: Instant?,
    /** Accepted orders: ready / delivered by this. */
    val promisedAt: Instant?,
    val items: List<VendorOrderItemResponse>,
    val notes: String?,
    val fulfillmentType: FulfillmentType,
    val address: String,
    val buildingFloor: String?,
    /** Road distance from the kitchen, same as the delivery quote; null without both locations. */
    val distanceKm: BigDecimal?,
    val customerName: String,
    val customerPhone: String,
    val paymentMethodId: String,
    val paymentStatus: PaymentStatus,
    val subtotal: BigDecimal,
    val deliveryFee: BigDecimal,
    val total: BigDecimal,
    /** Cash to collect at the door; null when it's already paid online. */
    val collectAmount: BigDecimal?,
    /** The kitchen's usual prep time, pre-filled in the Accept sheet (ORD-03). */
    val defaultPrepTimeMinutes: Int? = null
)

/** ORD-03 (TAB-316): 5 to 600 minutes. */
data class AcceptOrderRequest(
    val prepTimeMinutes: Int? = null
)

/** ORD-03 (TAB-316): one of [RejectReason]; OTHER needs a note. */
data class RejectOrderRequest(
    val reasonCode: String? = null,
    val note: String? = null
)

enum class RejectReason {
    OUT_OF_INGREDIENT,
    TOO_BUSY,
    CLOSING_EARLY,
    OUTSIDE_DELIVERY_AREA,
    OTHER
}

data class VendorOrderItemResponse(
    val name: String,
    val quantity: Int,
    /** The chosen options as one line ("Large, Extra cheese"); null when none. */
    val optionsText: String?,
    val allergens: List<AllergenTag>
)
