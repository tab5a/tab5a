package com.tab5a.backend.notification.service

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class AdminMenuItemRemovedNotificationListener(
    private val vendorNotificationService: VendorNotificationService
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMenuItemRemoved(event: AdminMenuItemRemovedEvent) {
        try {
            vendorNotificationService.createAdminMenuRemovalNotification(event)
        } catch (ex: Exception) {
            logger.error(
                "Failed to persist menu removal notification for itemId={} vendorId={} (removal and audit remain committed)",
                event.menuItemId,
                event.vendorId,
                ex
            )
        }
    }
}
