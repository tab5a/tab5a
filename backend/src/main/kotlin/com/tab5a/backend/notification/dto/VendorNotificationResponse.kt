package com.tab5a.backend.notification.dto

import com.tab5a.backend.notification.model.VendorNotification
import com.tab5a.backend.notification.model.VendorNotificationType
import java.time.Instant

data class VendorNotificationResponse(
    val id: Long,
    val type: VendorNotificationType,
    val title: String,
    val message: String,
    val createdAt: Instant,
    val readAt: Instant?
) {
    companion object {
        fun from(notification: VendorNotification) = VendorNotificationResponse(
            id = notification.id ?: throw IllegalStateException("Notification id must not be null"),
            type = notification.type,
            title = notification.title,
            message = notification.message,
            createdAt = notification.createdAt,
            readAt = notification.readAt
        )
    }
}

data class VendorNotificationPageResponse(
    val content: List<VendorNotificationResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)
