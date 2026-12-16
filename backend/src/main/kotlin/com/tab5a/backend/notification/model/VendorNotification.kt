package com.tab5a.backend.notification.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(
    name = "vendor_notifications",
    indexes = [
        Index(
            name = "idx_vendor_notifications_recipient_created",
            columnList = "recipient_user_id, created_at, id"
        )
    ]
)
class VendorNotification(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "recipient_user_id", nullable = false, updatable = false)
    val recipientUserId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, updatable = false, length = 50)
    val type: VendorNotificationType,

    @Column(nullable = false, updatable = false, length = 120)
    val title: String,

    @Column(nullable = false, updatable = false, length = 1000)
    val message: String,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "read_at")
    var readAt: Instant? = null
)
