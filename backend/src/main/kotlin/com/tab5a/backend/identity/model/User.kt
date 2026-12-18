package com.tab5a.backend.identity.model

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "users")
class User(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "firebase_uid", nullable = false, unique = true, length = 128)
    var firebaseUid: String,

    @Column(nullable = false, unique = true, length = 255)
    var email: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var role: Role = Role.CUSTOMER,

    @Column(name = "is_banned", nullable = false)
    var isBanned: Boolean = false,

    @Column(name = "lock_until")
    var lockUntil: Instant? = null,

    @Column(name = "deleted_at")
    var deletedAt: Instant? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(nullable = false, length = 100)
    var name: String = "",

    @Column(name = "handle", unique = true, length = 50)
    var handle: String? = null,

    @Column(name = "bio", length = 300)
    var bio: String? = null,

    @Column(name = "location", length = 100)
    var location: String? = null,

    @Column(name = "profile_image_key", length = 512)
    var profileImageKey: String? = null,

    @Column(name = "is_private", nullable = false)
    var isPrivate: Boolean = false,

    @Column(name = "is_verified", nullable = false)
    var isVerified: Boolean = false,

    @Column(name = "followers_count", nullable = false)
    var followersCount: Int = 0,

    @Column(name = "following_count", nullable = false)
    var followingCount: Int = 0
)
{
    val isDeleted: Boolean
        get() = deletedAt != null
}