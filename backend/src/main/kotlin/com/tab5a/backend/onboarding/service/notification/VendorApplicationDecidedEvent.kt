package com.tab5a.backend.onboarding.service.notification

import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import java.time.Instant

// vend-06 (TAB-58 / TAB-167): domain event emitted when an admin approves or rejects an application
data class VendorApplicationDecidedEvent(
    val applicationId: Long,
    val userId: Long,
    val kitchenName: String,
    val decision: VendorApplicationStatus,
    val rejectionReason: String?,
    val decidedAt: Instant
)