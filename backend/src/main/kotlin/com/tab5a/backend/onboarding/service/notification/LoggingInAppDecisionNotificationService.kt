package com.tab5a.backend.onboarding.service.notification

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class LoggingInAppDecisionNotificationService : VendorDecisionNotificationService {

    private val logger = LoggerFactory.getLogger(javaClass)

    override fun notifyDecision(event: VendorApplicationDecidedEvent) {
        logger.info(
            "Vendor application decision notification: applicationId={}, userId={}, kitchen='{}', decision={}, reason='{}', decidedAt={}",
            event.applicationId,
            event.userId,
            event.kitchenName,
            event.decision,
            event.rejectionReason ?: "N/A",
            event.decidedAt
        )
    }
}