package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.dto.RejectReason
import com.tab5a.backend.checkout.dto.VendorOrderResponse
import com.tab5a.backend.checkout.model.FulfillmentType
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Instant
import kotlin.math.ceil

/**
 * The vendor's answer to a new order (ORD-03, TAB-316). Both actions lock the order first, so an accept racing
 * the expiry job (or a reject) is decided by whoever gets the lock; the other gets `409 ORDER_STATUS_CHANGED`.
 */
@Service
class VendorOrderActionService(
    private val orderRepository: OrderRepository,
    private val orderStatusService: OrderStatusService,
    private val kitchenRepository: KitchenRepository,
    private val deliveryQuoteCalculator: DeliveryQuoteCalculator,
    private val orderRefunds: OrderRefunds,
    private val orderNotifier: OrderNotifier,
    private val vendorOrderService: VendorOrderService,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    /** PLACED → PREPARING, promising it by now + [prepTimeMinutes] + travel time (3 min per km). */
    @Transactional
    fun accept(vendorUserId: Long, orderId: Long, prepTimeMinutes: Int?): VendorOrderResponse {
        if (prepTimeMinutes == null || prepTimeMinutes !in MIN_PREP_MINUTES..MAX_PREP_MINUTES) {
            throw OrderApiException(
                HttpStatus.BAD_REQUEST, "INVALID_PREP_TIME",
                "Prep time must be between $MIN_PREP_MINUTES and $MAX_PREP_MINUTES minutes"
            )
        }
        val now = clock.instant()
        val order = lockNewOrder(vendorUserId, orderId, now)

        order.acceptedAt = now
        order.promisedAt = now.plusSeconds((prepTimeMinutes + travelMinutes(vendorUserId, order)) * 60L)
        orderStatusService.move(order, OrderStatus.PREPARING, OrderActor.VENDOR, vendorUserId, at = now)
        orderNotifier.accepted(order)
        return vendorOrderService.toResponse(vendorUserId, order)
    }

    /** PLACED → REJECTED with a reason; a paid online order is refunded. */
    @Transactional
    fun reject(vendorUserId: Long, orderId: Long, reasonCode: String?, note: String?): VendorOrderResponse {
        val reason = RejectReason.entries.firstOrNull { it.name == reasonCode?.trim()?.uppercase() }
            ?: throw OrderApiException(HttpStatus.BAD_REQUEST, "INVALID_REASON", "Choose why you're rejecting this order")
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        if (reason == RejectReason.OTHER && cleanNote == null) {
            throw OrderApiException(HttpStatus.BAD_REQUEST, "NOTE_REQUIRED", "Tell the customer why")
        }
        if (cleanNote != null && cleanNote.length > MAX_NOTE_LENGTH) {
            throw OrderApiException(HttpStatus.BAD_REQUEST, "NOTE_TOO_LONG", "Keep the note under $MAX_NOTE_LENGTH characters")
        }
        val now = clock.instant()
        val order = lockNewOrder(vendorUserId, orderId, now)

        orderRefunds.refundIfPaid(order)
        orderStatusService.move(order, OrderStatus.REJECTED, OrderActor.VENDOR, vendorUserId, reason.name, cleanNote, now)
        orderNotifier.rejected(order)
        return vendorOrderService.toResponse(vendorUserId, order)
    }

    /**
     * The vendor's PLACED order that has reached the kitchen, locked. 404 for another kitchen's order or one still
     * in the customer's grace period; 409 once it was answered or its accept time is up.
     */
    private fun lockNewOrder(vendorUserId: Long, orderId: Long, now: Instant): Order {
        val order = orderRepository.findByIdAndVendorIdForUpdate(orderId, vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")
        val sentToKitchenAt = order.sentToKitchenAt
        if (sentToKitchenAt == null || sentToKitchenAt.isAfter(now)) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")
        }
        if (order.status != OrderStatus.PLACED) throw OrderStatusService.statusChanged(order)
        val deadline = order.acceptDeadline
        if (deadline != null && !now.isBefore(deadline)) {
            // the timer job is about to expire it
            throw OrderApiException(
                HttpStatus.CONFLICT, "ORDER_STATUS_CHANGED", "The time to answer this order is up",
                mapOf("currentStatus" to OrderStatus.EXPIRED.name)
            )
        }
        return order
    }

    private fun travelMinutes(vendorUserId: Long, order: Order): Int {
        if (order.fulfillmentType != FulfillmentType.DELIVERY) return 0
        val kitchen = kitchenRepository.findByOwnerUserId(vendorUserId) ?: return 0
        val km = deliveryQuoteCalculator.quote(kitchen, order.deliveryLat, order.deliveryLng).distanceKm ?: return 0
        return ceil(km.toDouble() * DeliveryQuoteCalculator.MINUTES_PER_KM).toInt()
    }

    companion object {
        const val MIN_PREP_MINUTES = 5
        const val MAX_PREP_MINUTES = 600
        const val MAX_NOTE_LENGTH = 500
    }
}
