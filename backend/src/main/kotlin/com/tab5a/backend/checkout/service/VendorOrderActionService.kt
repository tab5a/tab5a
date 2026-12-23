package com.tab5a.backend.checkout.service

import com.tab5a.backend.checkout.dto.CancelReason
import com.tab5a.backend.checkout.dto.RefuseReason
import com.tab5a.backend.checkout.dto.RejectReason
import com.tab5a.backend.checkout.dto.VendorOrderResponse
import com.tab5a.backend.checkout.model.FulfillmentType
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.model.PaymentStatus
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
 * Everything a vendor does to an order: answer it (ORD-03, TAB-316) and move it along (ORD-04, TAB-319/320).
 * Every action locks the order first, so two actions on the same order (or one racing the timer job) run one
 * after the other and the loser gets `409 ORDER_STATUS_CHANGED`.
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
        val (reason, cleanNote) = reasonOf(RejectReason.entries, reasonCode, note, "Choose why you're rejecting this order")
        val now = clock.instant()
        val order = lockNewOrder(vendorUserId, orderId, now)

        orderRefunds.refundIfPaid(order)
        orderStatusService.move(order, OrderStatus.REJECTED, OrderActor.VENDOR, vendorUserId, reason, cleanNote, now)
        orderNotifier.rejected(order)
        return vendorOrderService.toResponse(vendorUserId, order)
    }

    /** PREPARING → READY. */
    @Transactional
    fun markReady(vendorUserId: Long, orderId: Long): VendorOrderResponse =
        progress(vendorUserId, orderId, OrderStatus.READY)

    /** READY → OUT_FOR_DELIVERY. */
    @Transactional
    fun markOutForDelivery(vendorUserId: Long, orderId: Long): VendorOrderResponse =
        progress(vendorUserId, orderId, OrderStatus.OUT_FOR_DELIVERY)

    /** OUT_FOR_DELIVERY → DELIVERED; cash on delivery counts as paid from here. */
    @Transactional
    fun markDelivered(vendorUserId: Long, orderId: Long): VendorOrderResponse =
        progress(vendorUserId, orderId, OrderStatus.DELIVERED) { order, now ->
            order.deliveredAt = now
            if (order.paymentStatus == PaymentStatus.PENDING) order.paymentStatus = PaymentStatus.PAID
        }

    /**
     * OUT_FOR_DELIVERY → REFUSED with a reason. The order stays stored with it so an admin can look into the
     * customer. A paid online order is not refunded automatically: that's the admin's call.
     */
    @Transactional
    fun markRefused(vendorUserId: Long, orderId: Long, reasonCode: String?, note: String?): VendorOrderResponse {
        val (reason, cleanNote) = reasonOf(RefuseReason.entries, reasonCode, note, "Choose what happened")
        return progress(vendorUserId, orderId, OrderStatus.REFUSED, reason, cleanNote)
    }

    /** PREPARING or READY → CANCELLED by the vendor; a paid online order is fully refunded. */
    @Transactional
    fun cancel(vendorUserId: Long, orderId: Long, reasonCode: String?, note: String?): VendorOrderResponse {
        val (reason, cleanNote) = reasonOf(CancelReason.entries, reasonCode, note, "Choose why you're cancelling")
        val order = lockOwnOrder(vendorUserId, orderId)
        // a new order is rejected, not cancelled; one on the way is delivered or refused
        if (order.status !in CANCELLABLE) throw OrderStatusService.statusChanged(order)
        val now = clock.instant()

        orderRefunds.refundIfPaid(order)
        orderStatusService.move(order, OrderStatus.CANCELLED, OrderActor.VENDOR, vendorUserId, reason, cleanNote, now)
        orderNotifier.statusChanged(order)
        return vendorOrderService.toResponse(vendorUserId, order)
    }

    /** ORD-04 (TAB-320): pushes the promised time back by 10, 15 or 30 minutes while it's still in the kitchen. */
    @Transactional
    fun extendEta(vendorUserId: Long, orderId: Long, extraMinutes: Int?): VendorOrderResponse {
        if (extraMinutes !in EXTRA_MINUTES) {
            throw OrderApiException(HttpStatus.BAD_REQUEST, "INVALID_EXTRA_MINUTES", "Add 10, 15 or 30 minutes")
        }
        val order = lockOwnOrder(vendorUserId, orderId)
        if (order.status !in EXTENDABLE) throw OrderStatusService.statusChanged(order)
        val now = clock.instant()

        order.promisedAt = (order.promisedAt ?: now).plusSeconds(extraMinutes!! * 60L)
        order.updatedAt = now
        orderRepository.save(order)
        orderNotifier.etaChanged(order)
        return vendorOrderService.toResponse(vendorUserId, order)
    }

    /** One step along the flow; `409 ORDER_STATUS_CHANGED` when the order isn't where that step starts. */
    private fun progress(
        vendorUserId: Long,
        orderId: Long,
        to: OrderStatus,
        reasonCode: String? = null,
        reasonNote: String? = null,
        before: (Order, Instant) -> Unit = { _, _ -> }
    ): VendorOrderResponse {
        val order = lockOwnOrder(vendorUserId, orderId)
        if (!order.status.canMoveTo(to)) throw OrderStatusService.statusChanged(order)
        val now = clock.instant()

        before(order, now)
        orderStatusService.move(order, to, OrderActor.VENDOR, vendorUserId, reasonCode, reasonNote, now)
        orderNotifier.statusChanged(order)
        return vendorOrderService.toResponse(vendorUserId, order)
    }

    /** The vendor's order, locked; 404 for another kitchen's. */
    private fun lockOwnOrder(vendorUserId: Long, orderId: Long): Order =
        orderRepository.findByIdAndVendorIdForUpdate(orderId, vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")

    /**
     * The vendor's PLACED order that has reached the kitchen, locked. 404 for one still in the customer's grace
     * period; 409 once it was answered or its accept time is up.
     */
    private fun lockNewOrder(vendorUserId: Long, orderId: Long, now: Instant): Order {
        val order = lockOwnOrder(vendorUserId, orderId)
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

    /** The reason's name and the trimmed note; 400 for an unknown reason, OTHER without a note, or a long note. */
    private fun <T : Enum<T>> reasonOf(
        reasons: List<T>,
        reasonCode: String?,
        note: String?,
        missingMessage: String
    ): Pair<String, String?> {
        val reason = reasons.firstOrNull { it.name == reasonCode?.trim()?.uppercase() }
            ?: throw OrderApiException(HttpStatus.BAD_REQUEST, "INVALID_REASON", missingMessage)
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        if (reason.name == OTHER && cleanNote == null) {
            throw OrderApiException(HttpStatus.BAD_REQUEST, "NOTE_REQUIRED", "Tell the customer why")
        }
        if (cleanNote != null && cleanNote.length > MAX_NOTE_LENGTH) {
            throw OrderApiException(HttpStatus.BAD_REQUEST, "NOTE_TOO_LONG", "Keep the note under $MAX_NOTE_LENGTH characters")
        }
        return reason.name to cleanNote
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
        private const val OTHER = "OTHER"
        val EXTRA_MINUTES = setOf(10, 15, 30)
        val CANCELLABLE = setOf(OrderStatus.PREPARING, OrderStatus.READY)
        val EXTENDABLE = setOf(OrderStatus.PREPARING, OrderStatus.READY)
    }
}
