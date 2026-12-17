package com.tab5a.backend.checkout.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/** Payment state of an order, separate from the order status (CART-05, TAB-189). */
enum class PaymentStatus {
    PENDING,
    PAID,
    FAILED,
    REFUNDED
}

/** Who made a status move. The vendor is one account, so VENDOR plus the user id is enough. */
enum class OrderActor {
    CUSTOMER,
    VENDOR,
    SYSTEM
}

/** One row per status move, written by every story that changes an order's status. */
@Entity
@Table(name = "order_status_history")
class OrderStatusHistory(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "order_id", nullable = false)
    val orderId: Long,

    @Column(name = "from_status", length = 20)
    @Enumerated(EnumType.STRING)
    val fromStatus: OrderStatus?,

    @Column(name = "to_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    val toStatus: OrderStatus,

    @Column(name = "changed_by_type", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    val changedByType: OrderActor,

    @Column(name = "changed_by_user_id")
    val changedByUserId: Long? = null,

    @Column(name = "reason_code", length = 40)
    val reasonCode: String? = null,

    @Column(name = "reason_note", length = 500)
    val reasonNote: String? = null,

    @Column(name = "changed_at", nullable = false)
    val changedAt: Instant
)
