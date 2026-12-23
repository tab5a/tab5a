package com.tab5a.backend.onboarding.service.notification

// vend-06 (TAB-167): channel-agnostic notification contract (in-app, email, or FCM push)
interface VendorDecisionNotificationService {
    fun notifyDecision(event: VendorApplicationDecidedEvent)
}