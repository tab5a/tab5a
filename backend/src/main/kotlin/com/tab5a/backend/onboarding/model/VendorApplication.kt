package com.tab5a.backend.onboarding.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "vendor_applications")
class VendorApplication(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "user_id", nullable = false)
    val userId: Long,

    @Column(name = "kitchen_name", nullable = false, length = 120)
    var kitchenName: String,

    @Column(name = "phone_number", nullable = false, length = 20)
    var phoneNumber: String,

    @Column(name = "neighborhood_area", nullable = false, length = 100)
    var neighborhoodArea: String,

    // private home-kitchen address: exposed ONLY on admin endpoints
    @Column(name = "exact_address", nullable = false, length = 255)
    var exactAddress: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_category", nullable = false, length = 40)
    var primaryCategory: CulinaryCategory,

    @Column(name = "kitchen_bio", length = 180)
    var kitchenBio: String? = null,

    @Column(name = "accepted_terms", nullable = false)
    val acceptedTerms: Boolean = true,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: VendorApplicationStatus = VendorApplicationStatus.PENDING,

    @Column(name = "reviewed_by_admin_id")
    var reviewedByAdminId: Long? = null,

    @Column(name = "reviewed_at")
    var reviewedAt: Instant? = null,

    @Column(name = "rejection_reason", length = 500)
    var rejectionReason: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)