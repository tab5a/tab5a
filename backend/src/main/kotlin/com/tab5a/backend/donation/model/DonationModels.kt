package com.tab5a.backend.donation.model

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
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant

enum class DonationUnit(val mealsPerUnit: Int) {
    PORTIONS(1),
    TRAYS(5),
    BOXES(1)
}

enum class DonationRecipientType {
    NEAREST_CHARITY,
    SPECIFIC_PARTNER,
    LOCAL_NEIGHBORS
}

enum class DonationHandoffMode {
    PICKUP,
    DROP_OFF
}

enum class DonationStatus {
    SCHEDULED,
    AWAITING_PICKUP,
    COURIER_ASSIGNED,
    COMPLETED,
    CANCELLED;

    val isEditable: Boolean
        get() = this == SCHEDULED || this == AWAITING_PICKUP || this == COURIER_ASSIGNED
}

@Entity
@Table(name = "charity_partners")
class CharityPartner(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(nullable = false, length = 140)
    var name: String,

    @Column(name = "branch_area", nullable = false, length = 120)
    var branchArea: String,

    @Column(nullable = false, length = 80)
    var city: String = "Alexandria",

    @Column(precision = 9, scale = 6)
    var latitude: BigDecimal? = null,

    @Column(precision = 9, scale = 6)
    var longitude: BigDecimal? = null,

    @Column(name = "contact_phone", length = 24)
    var contactPhone: String? = null,

    @Column(name = "is_verified", nullable = false)
    var isVerified: Boolean = true,

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "donation_batches")
class DonationBatch(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "vendor_id", nullable = false)
    val vendorId: Long,

    @Column(name = "menu_dish_id")
    var menuDishId: Long? = null,

    @Column(nullable = false, length = 140)
    var title: String,

    @Column(name = "photo_key", length = 512)
    var photoKey: String? = null,

    @Column(name = "thumbnail_key", length = 512)
    var thumbnailKey: String? = null,

    @Column(nullable = false)
    var quantity: Int,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var unit: DonationUnit,

    @Column(length = 500)
    var notes: String? = null,

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "donation_batch_tags", joinColumns = [JoinColumn(name = "donation_batch_id")])
    @Column(name = "tag", nullable = false, length = 40)
    var tags: MutableSet<String> = mutableSetOf(),

    @Column(name = "partner_id")
    var partnerId: Long? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_type", nullable = false, length = 24)
    var recipientType: DonationRecipientType,

    @Column(name = "pickup_start", nullable = false)
    var pickupStart: Instant,

    @Column(name = "pickup_end", nullable = false)
    var pickupEnd: Instant,

    @Enumerated(EnumType.STRING)
    @Column(name = "handoff_mode", nullable = false, length = 20)
    var handoffMode: DonationHandoffMode,

    @Column(name = "safety_confirmed", nullable = false)
    var safetyConfirmed: Boolean,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    var status: DonationStatus,

    @Column(name = "volunteer_name", length = 100)
    var volunteerName: String? = null,

    @Column(name = "volunteer_phone", length = 24)
    var volunteerPhone: String? = null,

    @Column(name = "volunteer_eta_minutes")
    var volunteerEtaMinutes: Int? = null,

    @Column(name = "completed_at")
    var completedAt: Instant? = null,

    @Column(name = "cancelled_at")
    var cancelledAt: Instant? = null,

    @Version
    @Column(nullable = false)
    var version: Long = 0,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
) {
    fun estimatedMeals(): Int = quantity * unit.mealsPerUnit
}
