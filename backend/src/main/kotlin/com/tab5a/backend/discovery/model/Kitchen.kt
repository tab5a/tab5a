package com.tab5a.backend.discovery.model

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalTime

@Entity
@Table(name = "kitchens")
class Kitchen(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "owner_user_id", nullable = false, unique = true)
    val ownerUserId: Long,

    @Column(nullable = false, length = 120)
    var name: String,

    @Column(name = "phone_number", nullable = false, length = 20)
    var phoneNumber: String,

    @Column(name = "neighborhood_area", nullable = false, length = 100)
    var neighborhoodArea: String,

    // Private kitchen location: used only to compute delivery quotes, never exposed to customers.
    @Column(precision = 9, scale = 6)
    var latitude: BigDecimal? = null,

    @Column(precision = 9, scale = 6)
    var longitude: BigDecimal? = null,

    @Column(name = "base_delivery_fee", nullable = false, precision = 10, scale = 2)
    var baseDeliveryFee: BigDecimal = BigDecimal("15.00"),

    @Column(name = "delivery_fee_per_km", nullable = false, precision = 10, scale = 2)
    var deliveryFeePerKm: BigDecimal = BigDecimal("5.00"),

    @Column(name = "prep_time_minutes", nullable = false)
    var prepTimeMinutes: Int = 30,

    @Column(name = "max_delivery_km", nullable = false, precision = 5, scale = 2)
    var maxDeliveryKm: BigDecimal = BigDecimal("10.00"),

    // ORD-01: the vendor's own choice. The status customers see comes from KitchenAvailability.evaluate,
    // which also applies busyUntil and the opening hours.
    @Enumerated(EnumType.STRING)
    @Column(name = "availability_status", nullable = false, length = 10)
    var availabilityStatus: KitchenAvailabilityStatus = KitchenAvailabilityStatus.OPEN,

    @Column(name = "busy_until")
    var busyUntil: Instant? = null,

    // Daily opening hours in Cairo time; both null = no fixed hours. closesAt before opensAt = open past midnight.
    @Column(name = "opens_at")
    var opensAt: LocalTime? = null,

    @Column(name = "closes_at")
    var closesAt: LocalTime? = null,

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "kitchen_payment_methods", joinColumns = [JoinColumn(name = "kitchen_id")])
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    var acceptedPaymentMethods: MutableSet<PaymentMethod> = mutableSetOf(PaymentMethod.CASH_ON_DELIVERY),

    @Column(name = "primary_category", nullable = false, length = 40)
    var primaryCategory: String,

    @Column(length = 180)
    var bio: String? = null,

    @Column(name = "image_url", length = 500)
    var imageUrl: String? = null,

    @Column(nullable = false, precision = 3, scale = 2)
    var rating: BigDecimal = BigDecimal("0.00"),

    @Column(name = "rating_count", nullable = false)
    var ratingCount: Int = 0,

    @Column(name = "follower_count", nullable = false)
    var followerCount: Int = 0,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)
