package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.model.FulfillmentType
import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.discovery.dto.DeliveryQuoteResponse
import com.tab5a.backend.discovery.dto.KitchenAvailabilityResponse
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.discovery.service.KitchenAvailability
import com.tab5a.backend.menu.model.MenuItem
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.time.Clock

/**
 * The checks an order has to pass before it can be placed (CART-05, TAB-305). They run when the customer
 * submits delivery details and again when they pick a payment method, before any charge or redirect,
 * because the kitchen or a dish can change in between.
 *
 * Each failure is an [OrderApiException] with its own code so the app can show the right message.
 */
@Component
class OrderChecks(
    private val deliveryQuoteCalculator: DeliveryQuoteCalculator,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /** `409 KITCHEN_UNAVAILABLE` unless the kitchen takes orders right now (Open, inside its hours, not Busy). */
    fun checkKitchenOpen(kitchen: Kitchen?): Kitchen {
        if (kitchen == null) {
            throw OrderApiException(HttpStatus.CONFLICT, KITCHEN_UNAVAILABLE, "This kitchen isn't taking orders")
        }
        val availability = KitchenAvailability.evaluate(kitchen, clock.instant())
        if (availability.status != KitchenAvailabilityStatus.OPEN) {
            val message = when (availability.status) {
                KitchenAvailabilityStatus.BUSY -> "${kitchen.name} is busy right now and isn't taking new orders"
                else -> "${kitchen.name} is closed right now"
            }
            throw OrderApiException(
                HttpStatus.CONFLICT, KITCHEN_UNAVAILABLE, message,
                mapOf("availability" to KitchenAvailabilityResponse.from(availability))
            )
        }
        return kitchen
    }

    /**
     * `409 ITEM_UNAVAILABLE` naming every dish in [requestedItemIds] that is missing, deleted, switched off or
     * marked sold out. [found] is what the database returned for those ids.
     */
    fun checkItemsAvailable(requestedItemIds: Collection<Long>, found: Collection<MenuItem>, namesById: Map<Long, String> = emptyMap()) {
        val foundById = found.associateBy { it.id }
        val unavailable = requestedItemIds.distinct().sorted().mapNotNull { id ->
            val item = foundById[id]
            when {
                item == null -> namesById[id] ?: "A dish"
                item.deletedAt != null || !item.isAvailable || item.isSoldOut -> item.name
                else -> null
            }
        }
        if (unavailable.isNotEmpty()) {
            throw OrderApiException(
                HttpStatus.CONFLICT, ITEM_UNAVAILABLE,
                "No longer available: ${unavailable.joinToString(", ")}",
                mapOf("items" to unavailable)
            )
        }
    }

    /**
     * The delivery quote for this address (same numbers as the kitchen page). `400 OUT_OF_RANGE` when it is a
     * delivery and the address is further than the kitchen delivers. Pickup and meeting point aren't range checked.
     */
    fun checkInRange(kitchen: Kitchen, fulfillmentType: FulfillmentType, lat: Double?, lng: Double?): DeliveryQuoteResponse {
        val quote = deliveryQuoteCalculator.quote(kitchen, lat, lng)
        if (fulfillmentType == FulfillmentType.DELIVERY && quote.outOfRange) {
            throw OrderApiException(
                HttpStatus.BAD_REQUEST, OUT_OF_RANGE,
                "${kitchen.name} doesn't deliver this far (up to ${kitchen.maxDeliveryKm.stripTrailingZeros().toPlainString()} km)",
                mapOf("distanceKm" to quote.distanceKm, "maxDeliveryKm" to kitchen.maxDeliveryKm)
            )
        }
        return quote
    }

    companion object {
        const val KITCHEN_UNAVAILABLE = "KITCHEN_UNAVAILABLE"
        const val ITEM_UNAVAILABLE = "ITEM_UNAVAILABLE"
        const val OUT_OF_RANGE = "OUT_OF_RANGE"
    }
}
