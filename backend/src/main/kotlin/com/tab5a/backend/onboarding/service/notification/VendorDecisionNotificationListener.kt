package com.tab5a.backend.onboarding.service.notification

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

// vend-06 (TAB-58 / TAB-167): fires only AFTER the decision DB transaction commits and isolates delivery errors
@Component
class VendorDecisionNotificationListener(
    private val notificationService: VendorDecisionNotificationService
) {

    private val logger = LoggerFactory.getLogger(javaClass)

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onApplicationDecided(event: VendorApplicationDecidedEvent) {
        try {
            notificationService.notifyDecision(event)
        } catch (ex: Exception) {
            logger.error(
                "Failed to dispatch vendor decision notification for applicationId={} (decision remains committed)",
                event.applicationId,
                ex
            )
        }
    }
}