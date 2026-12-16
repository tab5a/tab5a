package com.tab5a.backend.notification.service

import com.tab5a.backend.notification.dto.VendorNotificationPageResponse
import com.tab5a.backend.notification.dto.VendorNotificationResponse
import com.tab5a.backend.notification.model.VendorNotification
import com.tab5a.backend.notification.model.VendorNotificationType
import com.tab5a.backend.notification.repository.VendorNotificationRepository
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Service
class VendorNotificationService(
    private val vendorNotificationRepository: VendorNotificationRepository
) {
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun createAdminMenuRemovalNotification(event: AdminMenuItemRemovedEvent) {
        vendorNotificationRepository.save(
            VendorNotification(
                recipientUserId = event.vendorId,
                type = VendorNotificationType.ADMIN_MENU_ITEM_REMOVED,
                title = "Menu item removed",
                message = "Your dish \"${event.menuItemName}\" was removed by platform administration. Reason: ${event.reason}",
                createdAt = event.removedAt
            )
        )
    }

    @Transactional(readOnly = true)
    fun listForVendor(vendorId: Long, pageable: Pageable): VendorNotificationPageResponse {
        val page = vendorNotificationRepository
            .findAllByRecipientUserIdOrderByCreatedAtDescIdDesc(vendorId, pageable)
        return VendorNotificationPageResponse(
            content = page.content.map(VendorNotificationResponse::from),
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
            hasNext = page.hasNext()
        )
    }
}
