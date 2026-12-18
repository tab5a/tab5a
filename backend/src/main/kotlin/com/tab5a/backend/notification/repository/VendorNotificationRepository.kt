package com.tab5a.backend.notification.repository

import com.tab5a.backend.notification.model.VendorNotification
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface VendorNotificationRepository : JpaRepository<VendorNotification, Long> {
    fun findAllByRecipientUserIdOrderByCreatedAtDescIdDesc(
        recipientUserId: Long,
        pageable: Pageable
    ): Page<VendorNotification>
}
