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

enum class OrderStatus {
    PENDING, CONFIRMED, PAID, CANCELLED, DELIVERED
}

enum class CancellationReason {
    CUSTOMER_REQUEST, VENDOR_UNAVAILABLE, PAYMENT_ISSUE, OTHER
}

enum class FulfillmentType {
    DELIVERY, PICKUP, MEETING_POINT
}
