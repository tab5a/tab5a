package com.tab5a.backend.onboarding.dto

import jakarta.validation.constraints.Size

enum class VendorApplicationDecision {
    APPROVED,
    REJECTED
}

// adm-04 (TAB-61) & adm-05 (TAB-60): request payload for admin approve/reject decision
data class VendorApplicationDecisionRequest(
    val decision: VendorApplicationDecision,

    @field:Size(max = 500, message = "Rejection reason must be at most 500 characters")
    val reason: String? = null
)