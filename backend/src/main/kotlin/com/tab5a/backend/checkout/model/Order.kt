package com.tab5a.backend.checkout.model

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant

@Entity
@Table(name = "orders")
class Order(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "user_id", nullable = false)
    val userId: Long,

    @Column(name = "vendor_id", nullable = false)
    val vendorId: Long,

    @Column(name = "status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    var status: OrderStatus = OrderStatus.PENDING,

    @Column(name = "cancellation_reason", length = 32)
    @Enumerated(EnumType.STRING)
    var cancellationReason: CancellationReason? = null,

    @Column(name = "fulfillment_type", nullable = false, length = 24)
    @Enumerated(EnumType.STRING)
    var fulfillmentType: FulfillmentType = FulfillmentType.DELIVERY,

    @Column(name = "subtotal", nullable = false, precision = 10, scale = 2)
    val subtotal: BigDecimal,

    @Column(name = "delivery_fee", nullable = false, precision = 10, scale = 2)
    val deliveryFee: BigDecimal,

    @Column(name = "total", nullable = false, precision = 10, scale = 2)
    val total: BigDecimal,

    @Column(name = "payment_method_id", nullable = false, length = 20)
    var paymentMethodId: String,

    @Column(name = "phone", nullable = false, length = 20)
    val phone: String,

    @Column(name = "address", nullable = false, length = 500)
    val address: String,

    @Column(name = "delivery_lat")
    val deliveryLat: Double? = null,

    @Column(name = "delivery_lng")
    val deliveryLng: Double? = null,

    @Column(name = "building_floor", length = 200)
    val buildingFloor: String? = null,

    @Column(name = "notes", length = 1000)
    val notes: String? = null,

    @Column(name = "estimated_delivery_minutes", nullable = false)
    val estimatedDeliveryMinutes: Int,

    @Column(name = "redirect_url", length = 500)
    var redirectUrl: String? = null,

    // CART-05 (TAB-189): how the customer paid is tracked here, separate from where the order is.
    @Column(name = "payment_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    var paymentStatus: PaymentStatus = PaymentStatus.PENDING,

    // Order timeline. sent_to_kitchen_at = placed + 2 min grace; the kitchen doesn't see the order before it.
    @Column(name = "placed_at")
    var placedAt: Instant? = null,

    @Column(name = "sent_to_kitchen_at")
    var sentToKitchenAt: Instant? = null,

    @Column(name = "accept_deadline")
    var acceptDeadline: Instant? = null,

    @Column(name = "vendor_notified_at")
    var vendorNotifiedAt: Instant? = null,

    @Column(name = "accepted_at")
    var acceptedAt: Instant? = null,

    @Column(name = "promised_at")
    var promisedAt: Instant? = null,

    @Column(name = "delivered_at")
    var deliveredAt: Instant? = null,

    @Column(name = "commission_amount", precision = 10, scale = 2)
    var commissionAmount: BigDecimal? = null,

    // Why an order was rejected, cancelled or refused, and by whom.
    @Column(name = "reason_code", length = 40)
    var reasonCode: String? = null,

    @Column(name = "reason_note", length = 500)
    var reasonNote: String? = null,

    @Column(name = "cancelled_by", length = 20)
    @Enumerated(EnumType.STRING)
    var cancelledBy: OrderActor? = null,

    @Version
    @Column(name = "version", nullable = false)
    var version: Long = 0,

    @OneToMany(
        mappedBy = "order",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.EAGER
    )
    @OrderBy("id ASC")
    val items: MutableList<OrderItem> = mutableListOf(),

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

/**
 * PENDING = checkout not finished (the kitchen never sees it). PLACED onwards follows the flow in epic TAB-296.
 * How the customer paid is in [PaymentStatus], not here (the old CONFIRMED / PAID statuses are gone).
 */
enum class OrderStatus {
    PENDING, PLACED, PREPARING, READY, OUT_FOR_DELIVERY, DELIVERED,
    REJECTED, EXPIRED, CANCELLED, REFUSED;

    /** True when the order can't move any further. */
    val isFinal: Boolean get() = allowedNext().isEmpty()

    fun canMoveTo(next: OrderStatus): Boolean = next in allowedNext()

    /**
     * Every allowed move, in one place (flow in epic TAB-296). Nothing is skipped and nothing goes back.
     * Who may make a move (customer, vendor, system) is checked by the caller.
     */
    fun allowedNext(): Set<OrderStatus> = when (this) {
        PENDING -> setOf(PLACED, CANCELLED)
        PLACED -> setOf(PREPARING, REJECTED, EXPIRED, CANCELLED)
        PREPARING -> setOf(READY, CANCELLED)
        READY -> setOf(OUT_FOR_DELIVERY, CANCELLED)
        OUT_FOR_DELIVERY -> setOf(DELIVERED, REFUSED)
        DELIVERED, REJECTED, EXPIRED, CANCELLED, REFUSED -> emptySet()
    }
}

enum class CancellationReason {
    CUSTOMER_REQUEST, VENDOR_UNAVAILABLE, PAYMENT_ISSUE, OTHER
}

enum class FulfillmentType {
    DELIVERY, PICKUP, MEETING_POINT
}
