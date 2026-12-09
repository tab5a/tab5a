package com.tab5a.backend.discovery.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant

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
